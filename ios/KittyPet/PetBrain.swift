import Foundation
#if canImport(FoundationModels)
import FoundationModels
#endif

/// Lệnh Pet làm trên máy (chỉ những gì iOS cho app làm).
enum DeviceCommand: Equatable {
    /// Mở trang web hoặc app khác: thử địa chỉ app trước, không có app thì mở trang web.
    case openLink(name: String, app: URL?, web: URL)
    /// Phát đoạn nghe thử 30 giây bằng giọng hát thật của ca sĩ (iTunes Search API, 0.5.0).
    case playSong(PetLookup.Song)
    case openSettings
    /// iOS không cho app tắt hay khóa màn hình: Kitty ngủ, app giảm độ sáng thấp nhất và tối màn hình đến khi Sen chạm.
    case screenOff
    case brightness(up: Bool)
    case torch(on: Bool)
    case timer(minutes: Int)
    /// Đội/đeo/mang hoặc cởi đồ cho mèo bằng lời (23/12/2026). item = PetWear.rawValue; nil = cởi hết.
    /// 28/12/2026: color = PetWearColor.rawValue khi Sen nói màu ("Kitty đeo kính râm màu vàng"), nil = giữ màu đang chọn.
    case wear(item: String?, on: Bool, color: String? = nil)
}

/// Câu trả lời của bộ não: câu nói, động tác đi kèm, lệnh máy, và nguồn trả lời (để hiện cho người thử biết).
struct BrainReply {
    enum Source: String { case command = "Lệnh", memory = "Kitty nhớ", local = "Kitty offline", appleAI = "AI trên máy", localAI = "AI mở trên máy", cloudAI = "Gemini", lookup = "Tra cứu", fallback = "Kitty chưa hiểu" }
    var text: String
    var action: PetAction?
    var command: DeviceCommand?
    var source: Source
    /// Động tác nối tiếp khi chiêu hay động tác đã lên cấp cao (0.5.0): Kitty làm dài hơn.
    var encore: PetAction?
}

/// PyinccCore AI bản iPhone Demo (22/12/2026): bộ điều phối nhẹ nhất, chạy 100% trên máy, không máy chủ, không tốn phí.
/// Thứ tự: lệnh máy → trí nhớ (Sen kể về mình, hỏi Kitty nhớ gì; 23/12/2026) → lệnh động tác
/// → câu có sẵn (port từ LocalIntentMatcher/PetLocalDialogue của Android)
/// → AI có sẵn của Apple chạy trên máy (Apple Intelligence, iOS 26, nếu máy có và đã bật)
/// → AI mã nguồn mở chạy trên máy (Qwen2.5 0.5B qua llama.cpp, nếu Sen đã tải; dùng được khi tắt mạng)
/// → Gemini qua Firebase (chỉ khi đã cài và có mạng, không có key trong app) → câu trả lời thật thà.
@MainActor
final class PetBrain {
    private var lastPick: [String: Int] = [:]
    private var appleSession: AnyObject?
    private let memory: PetMemory?
    /// Điều chủ vừa dạy, chờ chủ xác nhận ("Kitty nhớ vậy nha?"). Chưa xác nhận thì không lưu.
    private var pendingTrick: PetMemory.Trick?
    private var pendingGreeting: String?
    private var appleTurns = 0
    /// PetCloudAI.failures lúc bắt đầu câu đang trả lời: Gemini vừa lỗi thì không gọi lại, đỡ tốn lượt trong ngày.
    private var failuresAtStart = 0
    private var cloudFailed: Bool { PetCloudAI.shared.failures != failuresAtStart }

    init(memory: PetMemory? = nil) {
        self.memory = memory
    }

    // MARK: - Chuẩn hóa chữ

    nonisolated static func normalize(_ text: String) -> String {
        let lower = text.lowercased().replacingOccurrences(of: "đ", with: "d")
        let folded = lower.folding(options: [.diacriticInsensitive, .caseInsensitive], locale: Locale(identifier: "vi_VN"))
        let mapped = folded.unicodeScalars.map { CharacterSet.alphanumerics.contains($0) && $0.isASCII ? Character($0) : " " }
        return String(mapped).split(separator: " ").joined(separator: " ")
    }

    nonisolated static func has(_ text: String, _ phrases: [String]) -> Bool {
        let padded = " \(text) "
        return phrases.contains { padded.contains(" \($0) ") }
    }

    private func pick(_ key: String, _ options: [String]) -> String {
        guard options.count > 1 else { return options.first ?? "" }
        let previous = lastPick[key]
        let choices = options.indices.filter { $0 != previous }
        let index = choices.randomElement() ?? 0
        lastPick[key] = index
        return options[index]
    }

    // MARK: - Trả lời

    /// Trả lời và tự chọn cảm xúc cho Kitty (chủ dự án 22/12/2026: "gom các cảm xúc vào render action tự động,
    /// đã có AI thì không thêm tác vụ menu"). Lệnh máy và lệnh động tác giữ nguyên động tác Sen bảo.
    func respond(to text: String, name: String) async -> BrainReply {
        var reply = await answer(text, name: name)
        if reply.source != .command, reply.action == nil || reply.action == .think,
           let feeling = Self.emotion(user: Self.normalize(text), reply: Self.normalize(reply.text)) {
            reply.action = feeling
        }
        return reply
    }

    /// Cảm xúc hợp với câu Sen nói (ưu tiên) hoặc câu Kitty trả lời. nil = giữ như cũ.
    nonisolated static func emotion(user n: String, reply r: String) -> PetAction? {
        // Chữ đã bỏ dấu nên tránh từ dễ nhầm (ôm/ốm, chân/chán, giỏi/giới, nhạc/nhắc, yêu/yếu, thương/thường).
        if has(n, ["do ngoc", "ngoc qua", "ngoc the", "xau xi", "xau qua", "do xau", "do dot", "ngu qua", "do hu", "hu qua", "bo may", "im di", "phien qua"]) { return .angry }
        if has(n, ["ghet", "khong thuong", "khong choi voi", "bo kitty", "bo em", "tam biet mai mai"]) { return .cry }
        if has(n, ["buon", "met qua", "met moi", "dang met", "chan qua", "chan ghe", "chan nan", "co don", "that bai", "diem kem", "bi la",
                   "bi om", "dang om", "dau dau", "muon khoc", "stress", "ap luc", "that tinh"]) { return .sorry }
        if has(n, ["yeu kitty", "yeu em", "yeu ban", "yeu lam", "yeu qua", "thuong kitty", "thuong em", "thuong lam", "thuong qua", "nho kitty", "nho em", "om cai"]) { return .thanks }
        // Được khen đẹp, dễ thương thì ngại ngùng; khen giỏi thì cười (23/12/2026).
        if has(n, ["dang yeu", "de thuong", "xinh", "cute", "dep qua", "dep ghe", "dep the"]) { return .shy }
        if has(n, ["gioi qua", "gioi ghe", "gioi lam", "gioi the", "ngoan", "tuyet voi"]) { return .laugh }
        if has(n, ["wow", "troi oi", "oi troi", "ui troi", "bat ngo", "that a", "that sao", "that khong", "ghe vay", "khong the tin"]) { return .surprised }
        if has(n, ["vui qua", "vui ghe", "hanh phuc", "dau roi", "duoc diem", "thang roi", "len luong", "sinh nhat", "chuc mung", "yeah"]) { return .clap }
        if has(n, ["nghe nhac", "bai nhac", "am nhac", "nhac hay", "bai hat", "hat cho"]) { return .groove }
        if has(r, ["haha", "ha ha", "hi hi", "hihi", "vui qua", "buon cuoi"]) { return .laugh }
        if has(r, ["xin loi", "tiec qua", "buon qua"]) { return .sorry }
        if has(r, ["thuong sen", "yeu sen"]) { return .thanks }
        return nil
    }

    private func answer(_ text: String, name: String) async -> BrainReply {
        failuresAtStart = PetCloudAI.shared.failures
        let n = Self.normalize(text)
        guard !n.isEmpty else { return BrainReply(text: "Sen nói thêm một chút nhé, tớ đang nghe đây.", source: .fallback) }
        // 0.5.0 (24/12/2026): xác nhận điều vừa dạy, chiêu đã học, dạy chiêu mới. Đứng trước lệnh máy để chiêu của chủ được ưu tiên.
        if let reply = confirmTeaching(n, name: name) { return reply }
        if let reply = teach(original: text, normalized: n, name: name) { return reply }
        if let reply = useTrick(n, name: name) { return reply }
        // 0.5.0: "Kitty hát bài …" (đoạn hát thật từ iTunes, Gemini giới thiệu), "tra cứu …" (Gemini); không được thì xử lý như cũ.
        if let reply = await sing(original: text, normalized: n, name: name) { return reply }
        if let reply = await lookup(original: text, normalized: n, name: name, explicitOnly: true) { return reply }
        if let reply = command(n, original: text, name: name) { return reply }
        if let reply = wearCommand(n, name: name) { return reply }
        // Trí nhớ đứng trước lệnh động tác: "tớ thích ăn cá" là điều để nhớ, không phải lệnh "ăn".
        if let memory {
            if let said = memory.recall(normalized: n, pet: name) {
                return BrainReply(text: said, action: .think, command: nil, source: .memory)
            }
            if let said = memory.learn(original: text, normalized: n, pet: name) {
                NSLog("KittyPetBridge memory learned=yes")
                return BrainReply(text: said, action: .clap, command: nil, source: .memory)
            }
        }
        if let reply = actionCommand(n, name: name) { return reply }
        if let reply = localIntent(n, name: name) { return reply }
        // Câu hỏi "… là gì / là ai": tra qua Gemini có internet trước khi để AI trên máy đoán.
        if let reply = await lookup(original: text, normalized: n, name: name, explicitOnly: false) { return reply }
        if let answer = await appleAnswer(text, name: name) {
            return BrainReply(text: answer, action: nil, command: nil, source: .appleAI)
        }
        // AI mở chạy trên máy (đã tải mô hình): trả lời được cả khi không có mạng.
        if let answer = await PetLocalLLM.shared.answer(text, name: name, memory: memory?.promptSummary ?? "") {
            return BrainReply(text: answer, action: nil, command: nil, source: .localAI)
        }
        // Có mạng và đã cài Firebase: hỏi Gemini (không có key trong app). Không được thì về câu offline.
        if !cloudFailed, let answer = await PetCloudAI.shared.answer(text, name: name) {
            return BrainReply(text: answer, action: .think, command: nil, source: .cloudAI)
        }
        return BrainReply(text: pick("fallback", [
            "\(name) chưa hiểu câu này. Sen hỏi ngắn hơn hoặc bảo tớ nhảy, hát, kể chuyện thử xem!",
            "Câu này khó quá, \(name) chưa biết trả lời. Sen thử nói \"Kitty nhảy đi\" nha.",
        ]), action: .think, source: .fallback)
    }

    // MARK: Lệnh máy

    private struct AppTarget { let keys: [String]; let name: String; let app: String?; let web: String; var search: String? = nil }
    private static let apps: [AppTarget] = [
        AppTarget(keys: ["youtube", "yu tup", "du tup"], name: "YouTube", app: "youtube://", web: "https://m.youtube.com", search: "https://m.youtube.com/results?search_query="),
        AppTarget(keys: ["messenger", "mes"], name: "Messenger", app: "fb-messenger://", web: "https://www.messenger.com"),
        AppTarget(keys: ["facebook", "phay buc", "fb"], name: "Facebook", app: "fb://", web: "https://m.facebook.com"),
        AppTarget(keys: ["zalo", "da lo"], name: "Zalo", app: "zalo://", web: "https://zalo.me"),
        AppTarget(keys: ["tiktok", "tik tok", "tich toc"], name: "TikTok", app: "snssdk1233://", web: "https://www.tiktok.com", search: "https://www.tiktok.com/search?q="),
        AppTarget(keys: ["instagram", "insta"], name: "Instagram", app: "instagram://", web: "https://www.instagram.com"),
        AppTarget(keys: ["ban do", "maps", "map"], name: "Bản đồ", app: "maps://", web: "https://maps.apple.com", search: "https://maps.apple.com/?q="),
        AppTarget(keys: ["nhac", "music"], name: "Nhạc", app: "music://", web: "https://music.apple.com"),
        AppTarget(keys: ["gmail", "mail", "email", "hop thu"], name: "Mail", app: "message://", web: "https://mail.google.com"),
        AppTarget(keys: ["safari", "trinh duyet", "web"], name: "Safari", app: nil, web: "https://www.google.com"),
        AppTarget(keys: ["google", "gu gou", "gu go"], name: "Google", app: nil, web: "https://www.google.com"),
    ]

    private func command(_ n: String, original: String, name: String) -> BrainReply? {
        let wantsOpen = Self.has(n, ["mo", "bat", "vao", "len", "open"])
        if Self.has(n, ["tat man hinh", "khoa man hinh", "tat dien thoai", "tat may", "tat dt", "khoa may", "khoa dien thoai"]) {
            return BrainReply(text: "iPhone không cho app tắt màn hình, nên \(name) đi ngủ và làm tối màn hình nè. Máy sẽ tự khóa như bình thường. Sen chạm là sáng lại.",
                              action: .sleep, command: .screenOff, source: .command)
        }
        if Self.has(n, ["thu may", "hom nay thu", "thu gi", "la thu may"]) {
            return BrainReply(text: "Hôm nay là \(Self.weekday()), ngày \(Self.date()).", action: .think, source: .command)
        }
        if Self.has(n, ["may gio", "bay gio la", "xem gio", "gio roi"]) {
            return BrainReply(text: "Bây giờ là \(Self.time()) nè Sen.", action: .think, source: .command)
        }
        if Self.has(n, ["ngay may", "ngay bao nhieu", "hom nay la ngay", "thang may"]) {
            return BrainReply(text: "Hôm nay là \(Self.weekday()), ngày \(Self.date()).", action: .think, source: .command)
        }
        if Self.has(n, ["den pin", "den flash", "den chieu"]) {
            let on = !Self.has(n, ["tat"])
            return BrainReply(text: on ? "\(name) bật đèn pin rồi nè!" : "\(name) tắt đèn pin rồi.", action: .clap,
                              command: .torch(on: on), source: .command)
        }
        if Self.has(n, ["do sang", "sang len", "toi lai", "toi di", "giam sang", "tang sang"]) {
            let up = Self.has(n, ["tang", "sang len", "cao"]) && !Self.has(n, ["giam", "toi"])
            return BrainReply(text: up ? "Tăng sáng cho Sen dễ nhìn nè." : "\(name) giảm sáng cho đỡ chói mắt nha.",
                              action: .stretch, command: .brightness(up: up), source: .command)
        }
        if Self.has(n, ["am luong", "to len", "nho lai", "tat tieng"]) {
            return BrainReply(text: "iPhone không cho app chỉnh âm lượng. Sen bấm nút âm lượng bên hông máy nhé.", action: .sorry, source: .command)
        }
        if Self.has(n, ["camera", "chup anh", "may anh"]) {
            return BrainReply(text: "iPhone không cho \(name) mở camera của app khác. Sen vuốt trái ở màn hình khóa để mở camera nhanh nhé.",
                              action: .sorry, source: .command)
        }
        if Self.has(n, ["goi dien", "nhan tin", "goi cho"]) {
            return BrainReply(text: "\(name) chưa gọi điện hay nhắn tin thay Sen được. Bản sau tớ sẽ học thêm nha.", action: .sorry, source: .command)
        }
        if Self.has(n, ["hen gio", "dat gio", "bam gio"]) {
            let minutes = n.split(separator: " ").compactMap { Int($0) }.first ?? 5
            let m = max(1, min(minutes, 120))
            return BrainReply(text: "\(name) hẹn giờ \(m) phút nha. Sen để app mở, hết giờ tớ gọi Sen.", action: .clap,
                              command: .timer(minutes: m), source: .command)
        }
        if Self.has(n, ["cai dat", "settings"]) && wantsOpen {
            return BrainReply(text: "\(name) mở Cài đặt của app cho Sen nè.", action: .hello, command: .openSettings, source: .command)
        }
        // Tìm: "tìm cách nấu phở", "google thời tiết", "mở YouTube tìm nhạc thiếu nhi" (tìm trong YouTube), "thời tiết hôm nay".
        let weather = Self.has(n, ["thoi tiet"]) ? (Self.searchQuery(original) ?? "thời tiết hôm nay") : nil
        if let query = weather ?? Self.searchQuery(original) {
            let encoded = Self.encode(query)
            let target = Self.apps.first { $0.search != nil && Self.has(n, $0.keys) }
            if let target, let search = target.search, let url = URL(string: search + encoded) {
                return BrainReply(text: "\(name) tìm \"\(query)\" trên \(target.name) cho Sen nè.", action: .think,
                                  command: .openLink(name: target.name, app: nil, web: url), source: .command)
            }
            if let url = URL(string: "https://www.google.com/search?q=\(encoded)") {
                return BrainReply(text: "\(name) tìm \"\(query)\" trên Google cho Sen nè.", action: .think,
                                  command: .openLink(name: "Google", app: nil, web: url), source: .command)
            }
        }
        if wantsOpen {
            for target in Self.apps where Self.has(n, target.keys) {
                guard let web = URL(string: target.web) else { continue }
                return BrainReply(text: "\(name) mở \(target.name) cho Sen nè!", action: .hello,
                                  command: .openLink(name: target.name, app: target.app.flatMap { URL(string: $0) }, web: web), source: .command)
            }
            if Self.has(n, ["ung dung", "app"]) {
                return BrainReply(text: "Sen nói tên app nhé, ví dụ \"mở YouTube\" hay \"mở Zalo\".", action: .think, source: .command)
            }
        }
        return nil
    }

    /// Mã hóa chặt (chỉ giữ chữ, số và - . _ ~) để dấu & + = # trong câu không làm hỏng địa chỉ tìm kiếm.
    nonisolated static func encode(_ text: String) -> String {
        let allowed = CharacterSet(charactersIn: "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789-._~")
        return text.addingPercentEncoding(withAllowedCharacters: allowed) ?? ""
    }

    /// Lấy nội dung cần tìm sau "tìm/tra cứu/google/search", bỏ lời đệm ("giúp tớ", "trên google", "đi", "nha").
    nonisolated static func searchQuery(_ original: String) -> String? {
        let words = original.split(whereSeparator: { $0.isWhitespace }).map(String.init)
        let keys: [[String]] = [["tìm", "kiếm"], ["tra", "cứu"], ["tra", "google"], ["search"], ["google"], ["tìm"], ["tra"]]
        let lowered = words.map { $0.lowercased().trimmingCharacters(in: .punctuationCharacters) }
        for key in keys {
            guard key.count <= lowered.count else { continue }
            for start in 0...(lowered.count - key.count) where Array(lowered[start..<start + key.count]) == key {
                var rest = Array(words[(start + key.count)...])
                let lead: Set<String> = ["giúp", "giùm", "hộ", "cho", "tớ", "mình", "tao", "sen", "về", "thông", "tin",
                                         "trên", "google", "web", "mạng", "xem", "kiếm", "với", "cái", "là", ":"]
                let tail: Set<String> = ["đi", "nha", "nhé", "nhá", "với", "giùm", "giúp", "hộ", "nào", "ạ", "trên", "google", "mạng", "web"]
                while let w = rest.first, lead.contains(w.lowercased().trimmingCharacters(in: .punctuationCharacters)) { rest.removeFirst() }
                while let w = rest.last, tail.contains(w.lowercased().trimmingCharacters(in: .punctuationCharacters)) { rest.removeLast() }
                let query = rest.joined(separator: " ").trimmingCharacters(in: .whitespacesAndNewlines.union(.punctuationCharacters))
                if query.count >= 2 { return query }
            }
        }
        return nil
    }

    // MARK: Lệnh động tác

    // MARK: Dạy chiêu (0.5.0, 24/12/2026)

    private static let yesWords = ["dung", "dung roi", "dung vay", "u", "uh", "um", "ok", "oke", "okay", "phai", "phai roi", "co", "nho nhe",
                                   "nho di", "nho nha", "chuan", "chuan roi", "yes", "duoc", "duoc roi", "dung the"]
    private static let noWords = ["khong", "khong phai", "sai", "sai roi", "thoi", "huy", "no", "khong dung", "dung nho", "khoi"]

    private func confirmTeaching(_ n: String, name: String) -> BrainReply? {
        guard pendingTrick != nil || pendingGreeting != nil else { return nil }
        let trick = pendingTrick, greeting = pendingGreeting
        pendingTrick = nil
        pendingGreeting = nil
        let firstWords = n.split(separator: " ").prefix(3).joined(separator: " ")
        let yes = Self.yesWords.contains { n == $0 || firstWords.hasPrefix($0 + " ") || firstWords == $0 }
        let no = Self.noWords.contains { n == $0 || firstWords.hasPrefix($0 + " ") || firstWords == $0 }
        guard yes != no else { return nil }  // không rõ đồng ý hay không: bỏ điều đang chờ, trả lời câu này như thường
        guard yes, let memory else {
            return BrainReply(text: "Vậy \(name) chưa nhớ. Sen dạy lại tớ nha.", action: .think, source: .memory)
        }
        if let trick {
            memory.saveTrick(trick)
            NSLog("KittyPetBridge trick saved trigger=%@ action=%@", PetLog.user(trick.trigger), trick.action ?? "-")
            return BrainReply(text: "\(name) nhớ rồi! Lần sau Sen nói \"\(trick.phrase)\" là tớ làm liền.", action: .clap, source: .memory)
        }
        if let greeting {
            memory.saveGreeting(greeting)
            NSLog("KittyPetBridge greeting saved")
            return BrainReply(text: "\(name) nhớ rồi! Từ mai mở app là tớ chào: \(greeting)", action: .hello, source: .memory)
        }
        return nil
    }

    private func useTrick(_ n: String, name: String) -> BrainReply? {
        // "Kitty, bùm chíu" cũng là câu "bùm chíu".
        var said = n
        for lead in ["kitty", Self.normalize(name)] where said.hasPrefix(lead + " ") { said = String(said.dropFirst(lead.count + 1)) }
        guard let memory, let found = memory.trick(for: said) ?? memory.trick(for: n) else { return nil }
        let (trick, leveledUp) = memory.useTrick(found)
        NSLog("KittyPetBridge trick used trigger=%@ level=%ld", PetLog.user(trick.trigger), trick.level)
        let action = trick.action.flatMap(PetAction.init(rawValue:)) ?? .clap
        var text = trick.line ?? pick("trick", ["\(name) làm liền nè!", "Chiêu Sen dạy đây!", "Xem \(name) nè!"])
        if leveledUp { text += " Chiêu này \(name) lên cấp \(trick.level) rồi đó!" }
        // Cấp 3 trở lên: làm thêm một động tác nối tiếp cho dài hơn, đẹp hơn.
        let encore: PetAction? = trick.level >= 3 ? (action == .clap ? .dance : .clap) : nil
        return BrainReply(text: text, action: action, command: nil, source: .memory, encore: encore)
    }

    /// "Khi tớ nói X thì (Kitty) Y", "dạy Kitty chào: Z". Chưa lưu: hỏi lại chủ trước.
    private func teach(original: String, normalized n: String, name: String) -> BrainReply? {
        let words = original.split(whereSeparator: { $0.isWhitespace }).map(String.init)
        let norms = words.map { Self.normalize($0) }
        // Câu chào riêng.
        for lead in ["day kitty chao", "kitty chao to la", "tu nay chao to la", "tu nay kitty chao to la", "day kitty cach chao"] {
            let leadWords = lead.split(separator: " ").map(String.init)
            guard let start = Self.find(leadWords, in: norms) else { continue }
            var rest = Array(words[(start + leadWords.count)...])
            while let first = rest.first, ["là", "la", ":", "rằng", "bằng", "câu"].contains(first.lowercased().trimmingCharacters(in: .punctuationCharacters)) || first == ":" { rest.removeFirst() }
            let line = rest.joined(separator: " ").trimmingCharacters(in: CharacterSet(charactersIn: " :\"“”'"))
            guard !line.isEmpty, line.count <= 100 else { return nil }
            pendingGreeting = line
            return BrainReply(text: "\(name) nhớ câu chào này nha: \(line). Đúng không Sen?", action: .think, source: .memory)
        }
        // Chiêu: khi tớ nói X thì Y.
        let leads = ["moi khi to noi", "moi khi toi noi", "moi khi minh noi", "khi to noi", "khi toi noi", "khi minh noi", "khi em noi",
                     "neu to noi", "neu toi noi", "neu minh noi", "luc to noi", "luc toi noi"]
        for lead in leads {
            let leadWords = lead.split(separator: " ").map(String.init)
            guard let start = Self.find(leadWords, in: norms) else { continue }
            let afterLead = start + leadWords.count
            guard let thi = norms[afterLead...].firstIndex(of: "thi"), thi > afterLead else { return nil }
            let phrase = words[afterLead..<thi].joined(separator: " ").trimmingCharacters(in: CharacterSet(charactersIn: " ,:\"“”'"))
            let trigger = Self.normalize(phrase)
            guard !trigger.isEmpty, trigger.split(separator: " ").count <= 8 else { return nil }
            var doWords = Array(words[(thi + 1)...])
            while let first = doWords.first, ["kitty", Self.normalize(name), "hay", "phai", "se", "thi", "ban", "em"].contains(Self.normalize(first)) { doWords.removeFirst() }
            let doNorm = Self.normalize(doWords.joined(separator: " "))
            var line: String?
            if let say = doWords.firstIndex(where: { Self.normalize($0) == "noi" }) {
                let said = doWords[(say + 1)...].joined(separator: " ").trimmingCharacters(in: CharacterSet(charactersIn: " :\"“”'"))
                if !said.isEmpty { line = String(said.prefix(100)) }
            }
            let action = actionCommand(doNorm, name: name)?.action ?? (line == nil ? nil : .hello)
            guard action != nil || line != nil else {
                return BrainReply(text: "\(name) chưa hiểu phải làm gì. Sen thử: khi tớ nói \(phrase) thì Kitty nhảy múa.", action: .think, source: .memory)
            }
            pendingTrick = PetMemory.Trick(trigger: trigger, phrase: phrase, action: action?.rawValue, line: line, uses: 0, created: Date())
            let what = [action.map { $0.title.lowercased() }, line.map { "nói \"\($0)\"" }].compactMap { $0 }.joined(separator: " và ")
            return BrainReply(text: "\(name) nhớ vậy nha: khi Sen nói \"\(phrase)\" thì tớ \(what). Đúng không?", action: .think, source: .memory)
        }
        return nil
    }

    // MARK: Hát và tra cứu (0.5.0, 24/12/2026)

    private func sing(original: String, normalized n: String, name: String) async -> BrainReply? {
        let words = original.split(whereSeparator: { $0.isWhitespace }).map(String.init)
        let norms = words.map { Self.normalize($0) }
        guard let bai = norms.indices.first(where: { i in
            norms[i] == "bai" && i > 0 && ["hat", "mo", "phat", "bat", "nghe", "choi"].contains(norms[i - 1])
        }) else { return nil }
        var rest = Array(words[(bai + 1)...])
        if let first = rest.first, Self.normalize(first) == "hat" { rest.removeFirst() }  // "mở bài hát …"
        let tail: Set<String> = ["di", "nha", "nhe", "voi", "giup", "gium", "ho", "nao", "a", "cho", "to", "nghe", "minh", "sen"]
        while let last = rest.last, tail.contains(Self.normalize(last)) { rest.removeLast() }
        let title = rest.joined(separator: " ").trimmingCharacters(in: .whitespacesAndNewlines.union(.punctuationCharacters))
        guard title.count >= 2 else {
            return BrainReply(text: "Sen muốn \(name) hát bài gì nè? Sen nói \"Kitty hát bài\" rồi tên bài nha.", action: .think, source: .lookup)
        }
        guard let song = await PetLookup.shared.song(title) else {
            return BrainReply(text: "\(name) chưa tìm thấy bài \"\(title)\". Sen kiểm tra mạng hoặc nói thêm tên ca sĩ nha.", action: .think, source: .lookup)
        }
        // Chủ dự án 24/12/2026: "phần tra cứu này cho dùng internet AI gemini": thông tin về bài do Gemini giới thiệu
        // (tính vào giới hạn câu Gemini mỗi ngày); iTunes chỉ dùng để lấy đoạn hát thật.
        // Chờ Gemini tối đa 3 giây để không bắt Sen đợi lâu mới được nghe hát (run 51553788438: Gemini mất 7 giây).
        let question = "Giới thiệu thật ngắn, một câu, về bài hát \"\(song.title)\" của \(song.artist)."
        let about: String? = await withTaskGroup(of: String?.self) { group in
            group.addTask { await PetCloudAI.shared.answer(question, name: name) }
            group.addTask { try? await Task.sleep(nanoseconds: 3_000_000_000); return nil }
            let first = await group.next() ?? nil
            group.cancelAll()
            return first
        }
        return BrainReply(text: "\(name) mở bài \(song.title) của \(song.artist) nè! " + (about.map { $0 + " " } ?? "")
                            + "Đoạn nghe thử 30 giây giọng ca sĩ thật, từ Apple Music.",
                          action: .groove, command: .playSong(song), source: .lookup)
    }

    private func lookup(original: String, normalized n: String, name: String, explicitOnly: Bool) async -> BrainReply? {
        var query: String?
        if Self.has(n, ["tra cuu", "tim hieu ve", "cho to biet ve", "cho minh biet ve"]) {
            let words = original.split(whereSeparator: { $0.isWhitespace }).map(String.init)
            let norms = words.map { Self.normalize($0) }
            for lead in [["tra", "cuu"], ["tim", "hieu", "ve"], ["cho", "to", "biet", "ve"], ["cho", "minh", "biet", "ve"]] {
                guard let start = Self.find(lead, in: norms) else { continue }
                var rest = Array(words[(start + lead.count)...])
                let skip: Set<String> = ["giup", "gium", "ho", "cho", "to", "minh", "sen", "ve", "thong", "tin", "xem", "voi"]
                while let first = rest.first, skip.contains(Self.normalize(first)) { rest.removeFirst() }
                let tail: Set<String> = ["di", "nha", "nhe", "voi", "gium", "giup", "ho", "nao", "a"]
                while let last = rest.last, tail.contains(Self.normalize(last)) { rest.removeLast() }
                query = rest.joined(separator: " ").trimmingCharacters(in: .whitespacesAndNewlines.union(.punctuationCharacters))
                break
            }
        } else if !explicitOnly {
            // "Mèo Ba Tư là gì?", "Sơn Tùng là ai?"
            let cleaned = original.trimmingCharacters(in: .whitespacesAndNewlines.union(.punctuationCharacters))
            let words = cleaned.split(whereSeparator: { $0.isWhitespace }).map(String.init)
            let norms = words.map { Self.normalize($0) }
            if words.count >= 3, norms.suffix(2) == ["la", "gi"] || norms.suffix(2) == ["la", "ai"] {
                var subject = Array(words.dropLast(2))
                if let first = subject.first, ["kitty", Self.normalize(name), "sen", "oi"].contains(Self.normalize(first)) { subject.removeFirst() }
                let joined = subject.joined(separator: " ").trimmingCharacters(in: .whitespacesAndNewlines.union(.punctuationCharacters))
                // Không tra chuyện của chính Sen hay Kitty ("tên tớ là gì", "Kitty là ai").
                let personal = ["to", "minh", "toi", "tao", "ban", "cau", "kitty", "em", "sen"]
                if !personal.contains(where: { Self.normalize(joined).split(separator: " ").contains(Substring($0)) }) { query = joined }
            }
        }
        guard let query, query.count >= 2, !cloudFailed else { return nil }
        // Tra cứu qua Gemini có internet (chủ dự án 24/12/2026: "phần tra cứu này cho dùng internet AI gemini"),
        // trong giới hạn câu Gemini mỗi ngày. Không có mạng, hết lượt hay chưa cài Firebase: để AI trên máy trả lời như cũ.
        guard let fact = await PetCloudAI.shared.answer("Tra cứu giúp tớ, trả lời đúng sự thật: \(query)", name: name) else {
            NSLog("KittyPetBridge lookup source=gemini ok=no")
            return nil
        }
        NSLog("KittyPetBridge lookup source=gemini ok=yes")
        return BrainReply(text: fact, action: .think, source: .cloudAI)
    }

    private static func find(_ target: [String], in words: [String]) -> Int? {
        guard !target.isEmpty, target.count <= words.count else { return nil }
        return (0...(words.count - target.count)).first { Array(words[$0..<$0 + target.count]) == target }
    }

    private func actionCommand(_ n: String, name: String) -> BrainReply? {
        let map: [(PetAction, [String])] = [
            (.ballet, ["ba le", "mua ba le"]),
            (.dance, ["nhay", "mua di", "nhay mua", "lac lu", "quay di", "hat di", "hat bai", "hat cho"]),
            (.angry, ["gian", "gian doi", "hon doi", "tuc gian", "noi gian", "gian di", "hu qua", "do hu"]),
            (.cry, ["khoc", "khoc nhe", "ghet", "buon di", "mit uot"]),
            (.clap, ["vo tay", "hoan ho"]),
            (.laugh, ["cuoi di", "cuoi len", "cuoi cai", "chuyen cuoi", "ke chuyen", "choc cuoi"]),
            (.eat, ["an di", "an ca", "an com", "doi bung", "cho an", "an gi"]),
            (.sleep, ["ngu di", "di ngu", "ngu ngon", "chuc ngu ngon"]),
            (.sit, ["ngoi xuong", "ngoi di", "ngoi im"]),
            (.lie, ["nam xuong", "nam ngua", "nam di", "lan ra"]),
            (.walk, ["di dao", "di bo", "di vong"]),
            (.stretch, ["vuon vai", "tap the duc", "duoi nguoi"]),
            (.think, ["suy nghi", "nghi di"]),
            (.sorry, ["xin loi"]),
            (.yawn, ["ngap di", "ngap thu"]),
            (.surprised, ["ngac nhien"]),
            (.shy, ["mac co", "ngai ngung"]),
            (.excited, ["mung ro", "vui len"]),
            (.thanks, ["cam on", "yeu kitty", "thuong kitty", "iu kitty", "yeu em", "thuong em", "iu em", "yeu lam", "thuong lam", "iu lam"]),
            (.hello, ["chao", "xin chao", "hello", "hi", "alo"]),
        ]
        for (action, keys) in map where Self.has(n, keys) {
            let text: String
            switch action {
            case .cry where Self.has(n, ["ghet"]): text = "Sen ghét \(name) thật hả… huhu, tớ buồn lắm…"
            case .angry where Self.has(n, ["hu qua", "do hu"]): text = "Hứ! \(name) không có hư đâu nha!"
            case .laugh where Self.has(n, ["ke chuyen", "chuyen cuoi", "choc cuoi"]):
                text = pick("joke", [
                    "Vì sao mèo không chơi bài? Vì sợ gặp con… chó! Hi hi.",
                    "Hôm qua \(name) đuổi theo cái đuôi cả buổi, mà nó cứ chạy theo tớ hoài.",
                    "Mèo đi học môn gì giỏi nhất? Môn ngủ trưa đó Sen!",
                ])
            case .dance where Self.has(n, ["hat di", "hat bai", "hat cho"]):
                text = pick("sing", ["Meo meo meo, rửa mặt như mèo… \(name) vừa hát vừa nhảy nè!",
                                     "La la la… \(name) hát chưa hay, Sen đừng cười nha."])
            case .thanks where Self.has(n, ["thuong", "yeu", "iu"]):
                text = pick("love", ["\(name) cũng thương Sen nhất luôn!", "Hì hì, \(name) yêu Sen nhiều lắm!"])
            case .hello: text = pick("hello", ["\(name) đây. Sen gọi tớ hả?", "Chào Sen! Hôm nay Sen vui không?"])
            default: text = pick(action.rawValue, action.lines).replacingOccurrences(of: "{pet}", with: name)
            }
            return BrainReply(text: text, action: action, source: .command)
        }
        return nil
    }

    // MARK: Đồ cho mèo bằng lời

    /// "Kitty đội nón sinh nhật", "đeo kính râm", "mang giày", "cởi mũ", "cởi hết đồ" (23/12/2026, chủ dự án: đồ để trong
    /// Store, user tự thay hoặc dùng; hành động thì tự động hoặc ra lệnh bằng giọng nói).
    private func wearCommand(_ n: String, name: String) -> BrainReply? {
        // 28/12/2026: bỏ mũ Noel; màu nói kèm ("Kitty đội nón sinh nhật màu hồng").
        let items: [(PetWear, [String])] = [
            (.party, ["non sinh nhat", "mu sinh nhat", "non tiec", "mu tiec", "mu chop"]),
            (.glasses, ["kinh ram", "kinh mat", "mat kinh", "kinh"]),
            (.shoes, ["giay", "dep le", "dep bong", "giay bong"]),
        ]
        let off = Self.has(n, ["coi", "thao", "go", "bo ra", "bo mu", "bo kinh", "bo giay", "cat"])
        let on = Self.has(n, ["doi", "deo", "mang", "mac", "thu", "xo", "cai"]) || (Self.has(n, ["di"]) && Self.has(n, ["giay", "dep le", "dep bong", "giay bong"]))
        if off && Self.has(n, ["het do", "het", "tat ca", "do ra"]) && !items.contains(where: { Self.has(n, $0.1) }) {
            return BrainReply(text: "\(name) cởi hết đồ rồi nè, nhẹ cả người!", action: .stretch, command: .wear(item: nil, on: false), source: .command)
        }
        guard on || off, let hit = items.first(where: { Self.has(n, $0.1) }) else { return nil }
        let item = hit.0
        if off {
            return BrainReply(text: "\(name) cởi \(item.title.lowercased()) ra rồi nè.", action: .stretch, command: .wear(item: item.rawValue, on: false), source: .command)
        }
        // Màu: "tím" không nhầm với "trái tim".
        var color: PetWearColor?
        if Self.has(n, ["hong", "mau hong"]) { color = .pink }
        if Self.has(n, ["mau tim"]) || (!Self.has(n, ["trai tim"]) && Self.has(n, ["tim"])) { color = .purple }
        if Self.has(n, ["trang", "mau trang"]) { color = .white }
        if Self.has(n, ["vang", "mau vang", "vang kim"]) { color = .gold }
        let shade = color.map { " màu \($0.title)" } ?? ""
        let line = pick("wear", ["\(name) \(item.verb) \(item.title.lowercased())\(shade) rồi nè, đẹp không Sen?",
                                 "Xong! \(item.title)\(shade) hợp với \(name) ghê!"])
        return BrainReply(text: line, action: .shy, command: .wear(item: item.rawValue, on: true, color: color?.rawValue), source: .command)
    }

    // MARK: Câu có sẵn

    private func localIntent(_ n: String, name: String) -> BrainReply? {
        func r(_ text: String, _ action: PetAction? = nil) -> BrainReply { BrainReply(text: text, action: action, source: .local) }
        if Self.has(n, ["ten gi", "ten cua ban", "ten la gi", "ban la ai", "em la ai", "may la ai", "em ten", "ten em", "ten ban"]) {
            return r(pick("name", ["Tớ là \(name), Pet của Sen.", "Tớ tên là \(name) nè. Sen nhớ gọi tên tớ nhé!",
                                   "\(name) đây! Sen muốn đổi tên tớ thì vào Cài đặt nha."]), .hello)
        }
        if Self.has(n, ["may tuoi", "bao nhieu tuoi", "tuoi roi"]) {
            return r(pick("age", ["\(name) còn bé lắm, mới ở với Sen thôi.", "Tuổi của \(name) tính bằng số lần Sen chơi với tớ đó!"]), .laugh)
        }
        if Self.has(n, ["thich gi", "thich an gi", "so thich", "thich lam gi"]) {
            return r(pick("likes", ["\(name) thích được vuốt ve, được ăn và được Sen nói chuyện cùng.",
                                    "Tớ thích cá, thích ngủ và thích nhất là chơi với Sen."]), .thanks)
        }
        if Self.has(n, ["biet lam gi", "lam duoc gi", "giup gi", "co the lam gi", "lam gi duoc"]) {
            return r("\(name) biết nhảy, múa, giận, khóc nhè, ăn, ngủ, kể chuyện, xem giờ, mở Google, YouTube, bật đèn pin. Sen thử nói \"Kitty nhảy đi\" xem!", .clap)
        }
        if Self.has(n, ["gioi qua", "de thuong", "dang yeu", "xinh qua", "dep qua", "cute", "ngoan qua"]) {
            return r(pick("praise", ["Hì hì, \(name) ngại quá. Cảm ơn Sen nha!", "Sen khen là \(name) vui cả ngày luôn!"]), .laugh)
        }
        if Self.has(n, ["chan qua", "dang chan", "chan the", "buon chan"]) {
            return r(pick("bored", ["Chán thì chơi với \(name) nè. Sen chạm tớ thử xem!", "Để \(name) nhảy cho Sen xem nha!"]), .dance)
        }
        if Self.has(n, ["chao buoi sang", "buoi sang"]) {
            return r(pick("morning", ["Chào buổi sáng Sen! \(name) dậy rồi nè.", "Sáng rồi! Chúc Sen một ngày thật vui nha."]), .stretch)
        }
        if Self.has(n, ["meo meo", "keu meo", "meo oi"]) {
            return r(pick("meow", ["Meo meo!", "Meo… meo meo!", "Meooo, \(name) nghe nè."]), .laugh)
        }
        if Self.has(n, ["dang lam gi", "lam gi vay", "o dau"]) {
            return r("\(name) đang ở phòng chơi với Sen nè. Sen muốn tớ làm gì nào?", .hello)
        }
        if Self.has(n, ["co nghe khong", "nghe thay khong", "nghe khong"]) {
            return r("Có! Sen bấm nút Mic rồi nói, nói xong tớ trả lời ngay.", .hello)
        }
        if Self.has(n, ["khoe khong", "on khong", "co khoe"]) {
            return r("\(name) khỏe lắm, đang ở đây với Sen nè.", .clap)
        }
        if Self.has(n, ["toi buon", "sen buon", "toi met", "sen met", "co don", "buon qua"]) {
            return r("Nếu Sen đang buồn hoặc mệt, mình nghỉ một chút nhé. \(name) vẫn ở đây với Sen.", .thanks)
        }
        if Self.has(n, ["mien phi", "co mat tien", "may chu", "server", "internet", "mang"]) {
            return r("\(name) chạy hoàn toàn trên máy của Sen: không máy chủ, không mất phí, tắt mạng vẫn chơi được.", .clap)
        }
        return nil
    }

    // MARK: AI có sẵn của Apple (chạy trên máy, miễn phí)

    /// Trạng thái để hiện trong Cài đặt.
    static var appleAIStatus: String {
        #if canImport(FoundationModels)
        if #available(iOS 26.0, *) {
            switch SystemLanguageModel.default.availability {
            case .available: return supportsVietnamese() ? "Đang dùng (chạy trên máy)" : "Có, nhưng chưa hỗ trợ tiếng Việt"
            case .unavailable(let reason):
                switch reason {
                case .deviceNotEligible: return "Máy này chưa hỗ trợ"
                case .appleIntelligenceNotEnabled: return "Chưa bật Apple Intelligence"
                case .modelNotReady: return "Đang tải mô hình trên máy"
                @unknown default: return "Chưa dùng được"
                }
            }
        }
        #endif
        return "Cần iOS 26 và máy có Apple Intelligence"
    }

    #if canImport(FoundationModels)
    @available(iOS 26.0, *)
    private static func supportsVietnamese() -> Bool {
        SystemLanguageModel.default.supportedLanguages.contains { $0.languageCode?.identifier == "vi" }
    }
    #endif

    private func appleAnswer(_ text: String, name: String) async -> String? {
        #if canImport(FoundationModels)
        if #available(iOS 26.0, *) {
            let model = SystemLanguageModel.default
            guard case .available = model.availability, Self.supportsVietnamese() else { return nil }
            let session: LanguageModelSession
            // Mở phiên mới sau 10 lượt để không đầy bộ nhớ ngữ cảnh của mô hình trên máy, và để đọc lại trí nhớ mới nhất.
            if appleTurns >= 10 { appleSession = nil; appleTurns = 0 }
            if let existing = appleSession as? LanguageModelSession {
                session = existing
            } else {
                // 0.5.0 (24/12/2026): đưa trí nhớ, độ thân và vài câu nói gần đây vào cho AI trên máy (không gửi lên mạng).
                let known = memory?.promptSummary ?? ""
                let recent = memory?.recentDialogue() ?? ""
                let context = (known.isEmpty ? "" : "Điều bạn đã biết về Sen: \(known). ")
                    + (recent.isEmpty ? "" : "Vài câu hai bạn nói gần đây (để nhớ mạch chuyện, không đọc lại):\n\(recent)")
                // 23/12/2026: gọi chủ đúng cách chủ chọn (PetAddress), không mặc định "Sen".
                session = LanguageModelSession(instructions: PetAddress.apply("""
                Bạn là \(name), một chú mèo Pet 3D dễ thương sống trong phòng của app Kitty Pet trên iPhone. \
                Người dùng là chủ của bạn, gọi là "Sen"; bạn xưng "tớ". Luôn trả lời bằng tiếng Việt, vui vẻ, ấm áp, \
                tối đa 2 câu ngắn, không dùng emoji, không markdown. Bạn không có internet, không mở được app khác, \
                không biết thời tiết hay tin tức mới; nếu không biết thì nói thật. Không bịa chuyện về đời tư của Sen. \
                Nếu Sen nhắc chuyện hôm qua hay chuyện cũ mà bạn không thấy trong trí nhớ thì nói là chưa nhớ, không đoán.
                """) + " " + PetAddress.promptNote + "\n" + PetAddress.apply(context))
                appleSession = session
                appleTurns = 0
            }
            do {
                appleTurns += 1
                let response = try await session.respond(to: text)
                let answer = response.content.trimmingCharacters(in: .whitespacesAndNewlines)
                guard !answer.isEmpty else { return nil }
                return String(answer.prefix(240))
            } catch {
                appleSession = nil
                NSLog("KittyPetBridge appleAI error=%@", String(describing: error))
                return nil
            }
        }
        #endif
        return nil
    }

    // MARK: Ngày giờ

    nonisolated static func weekday(_ date: Date = Date()) -> String {
        let names = ["Chủ nhật", "thứ Hai", "thứ Ba", "thứ Tư", "thứ Năm", "thứ Sáu", "thứ Bảy"]
        return names[(Calendar.current.component(.weekday, from: date) - 1) % 7]
    }
    nonisolated static func date(_ date: Date = Date()) -> String {
        let f = DateFormatter(); f.locale = Locale(identifier: "vi_VN"); f.dateFormat = "dd/MM/yyyy"; return f.string(from: date)
    }
    nonisolated static func time(_ date: Date = Date()) -> String {
        let f = DateFormatter(); f.locale = Locale(identifier: "vi_VN"); f.dateFormat = "HH:mm"; return f.string(from: date)
    }
}
