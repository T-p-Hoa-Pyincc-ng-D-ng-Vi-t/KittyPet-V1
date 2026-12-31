import Foundation
import Network
#if canImport(FirebaseCore) && canImport(FirebaseAILogic)
import FirebaseCore
import FirebaseAILogic
#if canImport(FirebaseAppCheck)
import FirebaseAppCheck
#endif
#endif

/// Gemini qua Firebase AI Logic (iOS Demo 22/12/2026, chủ dự án: "không gắn key ở client, thiết kế tạm data firebase
/// hoặc cloud google tôi đang có gói free").
///
/// - Không có key Gemini trong app: key nằm phía Firebase (Gemini Developer API). App chỉ chứa
///   GoogleService-Info.plist (mã nhận diện dự án Firebase, không phải key Gemini), được App Check bảo vệ.
/// - Chỉ chạy khi: bản build có thư viện Firebase + file GoogleService-Info.plist, máy có mạng, Sen bật trong Cài đặt.
///   Thiếu một trong các điều đó thì Kitty vẫn chạy offline như cũ (lệnh, câu có sẵn, AI của Apple trên máy).
/// - Chỉ gửi câu hỏi Kitty chưa trả lời được offline; không gửi giọng nói, ảnh, tên hay dữ liệu khác.
/// - Giới hạn chi phí (22/12/2026, chủ dự án: "kiểm tra bật AI tốn phí nhiều không lên đặt giới hạn"): mỗi máy tối đa
///   50 câu Gemini một ngày (khóa KittyCloudDailyLimit trong Info.plist), mỗi câu trả lời tối đa 256 token. Hết lượt thì
///   Kitty trả lời offline đến hôm sau. Dự án pyincc-ai-pet đang ở gói Blaze (trả theo mức dùng), nên giới hạn này giữ chi phí
///   thấp; Firebase còn giới hạn 100 câu/phút mỗi người.
/// - App Check (Firebase bắt buộc với AI Logic từ 02/11/2026): máy thật dùng App Attest (dự phòng DeviceCheck), máy ảo
///   dùng mã debug. CI đặt sẵn mã debug từ secret APP_CHECK_DEBUG_TOKEN; mã đó phải được đăng ký trong Firebase.
/// Cách bật (cần chủ dự án đồng ý, làm trong Firebase của họ).
@MainActor
final class PetCloudAI {
    static let shared = PetCloudAI()
    nonisolated static let enabledKey = "cloud_ai_on"
    /// Mẫu rẻ nhất còn hỗ trợ; đổi được bằng khóa KittyCloudModel trong Info.plist mà không sửa code.
    static var modelName: String {
        (Bundle.main.object(forInfoDictionaryKey: "KittyCloudModel") as? String).flatMap { $0.isEmpty ? nil : $0 } ?? "gemini-3.5-flash-lite"
    }

    private let monitor = NWPathMonitor()
    private(set) var online = true
    private var configured = false
    private var lastError: String?
    private var appCheckLogged = false

    /// Số câu Gemini tối đa mỗi máy mỗi ngày; đổi bằng khóa KittyCloudDailyLimit trong Info.plist.
    static var dailyLimit: Int {
        let v = (Bundle.main.object(forInfoDictionaryKey: "KittyCloudDailyLimit") as? NSNumber)?.intValue
            ?? Int(Bundle.main.object(forInfoDictionaryKey: "KittyCloudDailyLimit") as? String ?? "") ?? 50
        return max(0, v)
    }
    /// Độ dài trả lời tối đa (token) cho mỗi câu.
    static let maxOutputTokens = 256
    private static let dayKey = "cloud_day", countKey = "cloud_count"
    private static var today: String {
        let f = DateFormatter(); f.calendar = Calendar(identifier: .gregorian); f.dateFormat = "yyyy-MM-dd"
        return f.string(from: Date())
    }
    /// Số câu đã gửi Gemini hôm nay trên máy này.
    var usedToday: Int {
        let d = UserDefaults.standard
        return d.string(forKey: Self.dayKey) == Self.today ? d.integer(forKey: Self.countKey) : 0
    }
    /// Số lần gọi Gemini bị lỗi hoặc quá giờ từ khi mở app. PetBrain dùng để không gọi lại trong cùng một câu.
    private(set) var failures = 0

    private func countOne() {
        let d = UserDefaults.standard
        d.set(Self.today, forKey: Self.dayKey)
        d.set(usedToday + 1, forKey: Self.countKey)
    }

    private init() {
        monitor.pathUpdateHandler = { path in
            let ok = path.status == .satisfied
            Task { @MainActor in PetCloudAI.shared.online = ok }
        }
        monitor.start(queue: DispatchQueue(label: "kittypet.network"))
    }

    /// File cấu hình nằm trong thư mục FirebaseConfig của app (CI ghi từ secret), hoặc ở gốc app.
    static var configPath: String? {
        Bundle.main.path(forResource: "GoogleService-Info", ofType: "plist", inDirectory: "FirebaseConfig")
            ?? Bundle.main.path(forResource: "GoogleService-Info", ofType: "plist")
    }
    static var hasConfigFile: Bool { configPath != nil }

    static var sdkLinked: Bool {
        #if canImport(FirebaseCore) && canImport(FirebaseAILogic)
        return true
        #else
        return false
        #endif
    }

    var enabled: Bool { UserDefaults.standard.object(forKey: Self.enabledKey) as? Bool ?? true }
    var usable: Bool { Self.sdkLinked && Self.hasConfigFile && enabled && online }

    /// Dòng trạng thái cho Cài đặt.
    var status: String {
        if !Self.sdkLinked || !Self.hasConfigFile { return "Chưa cài (bản này chạy offline)" }
        if !enabled { return "Đang tắt" }
        if !online { return "Không có mạng, Kitty trả lời offline" }
        if usedToday >= Self.dailyLimit { return "Hết \(Self.dailyLimit) câu hôm nay, mai dùng tiếp" }
        if let lastError { return "Lỗi gần nhất: \(lastError)" }
        return "Sẵn sàng (\(Self.modelName)), hôm nay \(usedToday)/\(Self.dailyLimit) câu"
    }

    /// Gọi một lần lúc mở app. Không có file cấu hình thì không làm gì (Firebase sẽ văng app nếu cấu hình thiếu file).
    func configureIfPossible() {
        #if canImport(FirebaseCore) && canImport(FirebaseAILogic)
        guard !configured, Self.hasConfigFile else { return }
        #if canImport(FirebaseAppCheck)
        #if DEBUG || targetEnvironment(simulator)
        AppCheck.setAppCheckProviderFactory(AppCheckDebugProviderFactory())
        // Chỉ ghi có hay không, không ghi mã.
        NSLog("KittyPetBridge appcheck provider=debug preset=%@",
              ProcessInfo.processInfo.environment["FIRAAppCheckDebugToken"]?.isEmpty == false ? "yes" : "no")
        #else
        AppCheck.setAppCheckProviderFactory(KittyAppCheckFactory())
        #endif
        #endif
        if FirebaseApp.app() == nil {
            guard let path = Self.configPath, let options = FirebaseOptions(contentsOfFile: path) else { return }
            FirebaseApp.configure(options: options)
        }
        configured = true
        #endif
    }

    /// Trả lời ngắn bằng Gemini; nil nếu không dùng được, quá 10 giây hoặc lỗi (Kitty quay về câu offline).
    func answer(_ question: String, name: String) async -> String? {
        NSLog("KittyPetBridge cloud ask sdk=%@ config=%@ on=%@ online=%@", Self.sdkLinked ? "yes" : "no",
              Self.hasConfigFile ? "yes" : "no", enabled ? "yes" : "no", online ? "yes" : "no")
        guard usable else { return nil }
        configureIfPossible()
        guard configured else { NSLog("KittyPetBridge cloud error=not configured"); return nil }
        guard usedToday < Self.dailyLimit else {
            NSLog("KittyPetBridge cloud capped used=%ld limit=%ld", usedToday, Self.dailyLimit)
            return nil
        }
        #if canImport(FirebaseCore) && canImport(FirebaseAILogic)
        await logAppCheckOnce()
        countOne()
        // 23/12/2026: gọi chủ đúng cách chủ chọn (PetAddress); câu của chủ giữ nguyên, không thay chữ.
        let rules = PetAddress.apply("""
        Bạn là \(name), một chú mèo hồng dễ thương trong app Kitty Pet, đang nói chuyện với chủ (gọi là Sen).
        Trả lời bằng tiếng Việt, tối đa 2 câu ngắn, giọng vui vẻ, thân thiện, phù hợp mọi lứa tuổi.
        Không bịa thông tin; không chắc thì nói là chưa biết. Không xin thông tin cá nhân.
        """) + PetAddress.promptNote
        let prompt = rules + "\nCâu của chủ: \(question)"
        let model = FirebaseAI.firebaseAI(backend: .googleAI()).generativeModel(
            modelName: Self.modelName,
            generationConfig: GenerationConfig(temperature: 0.8, maxOutputTokens: Self.maxOutputTokens))
        do {
            let text = try await withThrowingTaskGroup(of: String?.self) { group in
                group.addTask { try await model.generateContent(prompt).text }
                group.addTask { try await Task.sleep(nanoseconds: 10_000_000_000); return nil }
                let first = try await group.next() ?? nil
                group.cancelAll()
                return first
            }
            lastError = text == nil ? "quá 10 giây" : nil
            if text == nil { failures += 1 }
            let clean = text?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
            NSLog("KittyPetBridge cloud answered=%@ chars=%ld used=%ld/%ld", clean.isEmpty ? "no" : "yes", clean.count,
                  usedToday, Self.dailyLimit)
            return clean.isEmpty ? nil : String(clean.prefix(400))
        } catch {
            failures += 1
            lastError = String(describing: error).prefix(80).description
            NSLog("KittyPetBridge cloud error=%@", String(describing: error))
            return nil
        }
        #else
        return nil
        #endif
    }

    /// Lần đầu hỏi Gemini: thử lấy mã App Check để biết lỗi do App Check hay do AI Logic (chỉ ghi kết quả, không ghi mã).
    private func logAppCheckOnce() async {
        guard !appCheckLogged else { return }
        appCheckLogged = true
        #if canImport(FirebaseAppCheck)
        do {
            _ = try await AppCheck.appCheck().token(forcingRefresh: false)
            NSLog("KittyPetBridge appcheck token=ok")
        } catch {
            NSLog("KittyPetBridge appcheck token=error %@", String(describing: error).prefix(300).description)
        }
        #endif
    }
}

#if canImport(FirebaseCore) && canImport(FirebaseAppCheck)
/// Máy thật: App Attest (iOS 14+), máy không hỗ trợ thì dùng DeviceCheck.
final class KittyAppCheckFactory: NSObject, AppCheckProviderFactory {
    func createProvider(with app: FirebaseApp) -> AppCheckProvider? {
        if let attest = AppAttestProvider(app: app) { return attest }
        return DeviceCheckProvider(app: app)
    }
}
#endif
