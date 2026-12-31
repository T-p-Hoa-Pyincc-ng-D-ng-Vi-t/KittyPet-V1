import AVFoundation
import Foundation
import SwiftUI
import UIKit

/// Một dòng nói chuyện nổi trên phòng (chủ dự án 17/12/2026: một dòng lịch sử và một dòng đang nói, tắt app là mất).
struct TalkLine: Identifiable, Equatable {
    let id = UUID()
    let fromUser: Bool
    let text: String
}

/// Bộ điều khiển Pet ở Home bản iOS Demo (22/12/2026): chọn động tác, gửi sang trang 3D (webpet/pet.js), nói, nghe,
/// gọi PyinccCore AI (PetBrain) và làm lệnh máy. Quy tắc giữ như Android:
/// - Chạm vào Pet thì dừng ngay việc đang làm và phản ứng (không xếp hàng đợi).
/// - Giờ ngủ 23:00–06:00: Pet ngủ; chạm thì thức chơi, 5 phút không chạm thì ngủ lại.
/// - Không chạy ngầm: app ẩn hoặc tắt màn hình thì dừng vẽ, dừng nói, tắt Mic.
@MainActor
final class PetController: ObservableObject {
    @Published var ready = false
    @Published var failure: String?
    @Published private(set) var busy = false
    @Published private(set) var sleeping = false
    @Published private(set) var thinking = false
    @Published private(set) var inspect = false
    @Published private(set) var effect: PetEffect?
    @Published private(set) var effectStarted = Date()
    @Published private(set) var currentAction: PetAction?
    @Published private(set) var talk: [TalkLine] = []
    @Published private(set) var dimmed = false
    @Published private(set) var timerEnd: Date?
    @Published private(set) var active = true
    /// Lời giải thích trước khi iPhone hỏi quyền Mic (hợp đồng âm thanh: giải thích rồi mới xin quyền).
    @Published var askMic = false
    /// Đang nói chuyện bằng giọng: Kitty trả lời xong thì Mic tự mở lại; im 5 giây là tắt Mic (24/12/2026).
    @Published private(set) var conversing = false

    weak var web: PetWebBridge?
    let voice = PetVoice()
    /// Kitty học thói quen của Sen, lưu trên máy (23/12/2026).
    let memory = PetMemory()
    private lazy var brain = PetBrain(memory: memory)

    private var version = 0
    private var token = 0
    private var skin = "original"
    private var currentStep: PetStep?
    private var lastInteraction = Date()
    private var nextIdleGap: TimeInterval = 20
    private var recentTaps: [Date] = []
    /// Pet đang dỗi vì bị chọc nhiều: chạm nhẹ một lần trong lúc này thì làm hòa.
    private var upsetUntil = Date.distantPast
    /// Nhạc từ app khác: bắt đầu nghe thấy lúc nào, bài đã giới thiệu, lần nhún gần nhất.
    private var musicSince: Date?
    private var musicSongKey: String?
    private var lastGroove = Date.distantPast
    private var savedBrightness: CGFloat?
    private var loopStarted = false
    private var lastPick: [String: Int] = [:]
    /// Số lần còn chờ câu trả lời lời chào lần đầu (cách gọi, nam hay nữ, mấy tuổi).
    private var introAsks = 0
    // Biểu cảm nhận thức (23/12/2026)
    private var lastUserAt = Date()
    private var lastBored = Date()
    private var lastBatteryTalk = Date.distantPast
    private var lastBatteryState: UIDevice.BatteryState = .unknown
    private var lastShake = Date.distantPast
    private let shake = PetShake()
    private static let lastSeenKey = "last_seen"
    /// Miệng mấp máy tới lúc này dù giọng đọc tắt hoặc máy chưa báo bắt đầu đọc (iOS Demo 22/12/2026, chủ dự án:
    /// "kiểm tra action mouth miệng mèo chưa nói chuyện").
    private var mouthUntil = Date.distantPast
    private var mouthToken = 0

    var name: String {
        let value = (UserDefaults.standard.string(forKey: "pet_name") ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
        return value.isEmpty ? "Kitty" : value
    }
    static var highQuality: Bool { UserDefaults.standard.object(forKey: "graphics_hq") as? Bool ?? true }
    static var autoPlay: Bool { UserDefaults.standard.object(forKey: "auto_play") as? Bool ?? true }
    nonisolated static let demoAwake = CommandLine.arguments.contains("-demoAwake")

    init() {
        voice.onSpeakingChanged = { [weak self] _ in self?.refreshJaw() }
    }

    // MARK: - Giờ ngủ

    nonisolated static func isSleepHour(_ date: Date = Date()) -> Bool {
        if demoAwake { return false }
        let hour = Calendar.current.component(.hour, from: date)
        return hour >= 23 || hour < 6
    }
    static let nightAwakeSeconds: TimeInterval = 5 * 60

    // MARK: - Vòng đời

    func onReady() {
        ready = true
        failure = nil
        lastInteraction = Date()
        memory.noteDay()  // 0.5.0: đếm ngày chơi cùng (độ thân thiết)
        // Máy ảo CI: giả như sáng hôm sau mở app lần đầu (các ảnh chụp trước đã mở app nhiều lần trong ngày).
        if CommandLine.arguments.contains("-demoNewDay") { UserDefaults.standard.removeObject(forKey: "greet_day") }
        startLoop()
        UIDevice.current.isBatteryMonitoringEnabled = true
        shake.onShake = { [weak self] in self?.shaken() }
        if active { shake.start() }
        if CommandLine.arguments.contains("-demoAway") {  // cờ đứng cuối, không có giá trị theo sau (run 51418339820 bỏ sót)
            UserDefaults.standard.set(Date().addingTimeInterval(-5 * 3600).timeIntervalSince1970, forKey: Self.lastSeenKey)
        }
        if CommandLine.arguments.contains("-demoShake") {
            Task { @MainActor [weak self] in
                try? await Task.sleep(nanoseconds: 800_000_000)
                self?.shaken()
            }
            return
        }
        if let raw = Self.argument(after: "-demoAction"), let action = PetAction(rawValue: raw) {
            Task { @MainActor [weak self] in
                try? await Task.sleep(nanoseconds: 800_000_000)
                self?.play(action)
            }
            return
        }
        // Ảnh chụp tự động trên máy ảo: chạm đầu Pet (-demoTap 0.8), bài hát giả trong app Nhạc (-demoMusic "Tên|Ca sĩ").
        // Máy ảo CI (0.5.2): đang nhảy thì chạm đầu, Kitty phải dừng ngay và phản ứng.
        if CommandLine.arguments.contains("-demoTapDuring") {
            Task { @MainActor [weak self] in
                try? await Task.sleep(nanoseconds: 800_000_000)
                self?.play(.dance, line: "")
                try? await Task.sleep(nanoseconds: 1_500_000_000)
                self?.tapped(at: 0.8)
            }
            return
        }
        // Máy ảo CI (0.5.6): bấm Mic lần đầu rồi chọn "Cho phép và bắt đầu nói": phải vào lượt nghe ngay,
        // thẻ giải thích không được mở lại (lỗi 0.5.5: bấm Cho phép lại hiện thẻ, không bao giờ xin quyền).
        if CommandLine.arguments.contains("-demoMicAllow") {
            Task { @MainActor [weak self] in
                try? await Task.sleep(nanoseconds: 800_000_000)
                self?.listen()
                try? await Task.sleep(nanoseconds: 600_000_000)
                if self?.askMic == true { self?.answerMic(allow: true) }
            }
            return
        }
        // Máy ảo CI (0.5.2): bật xoay 360 và phóng to, xoay và phóng bằng lệnh (máy ảo không có ngón tay), đọc lại góc máy quay.
        if CommandLine.arguments.contains("-demoInspect") {
            Task { @MainActor [weak self] in
                try? await Task.sleep(nanoseconds: 800_000_000)
                guard let self else { return }
                self.toggleInspect()
                try? await Task.sleep(nanoseconds: 1_000_000_000)
                self.web?.run("""
                (function(){var v=document.getElementById('pet'); if(!v) return;
                 v.cameraOrbit='135deg 70deg 1.9m';
                 setTimeout(function(){var o=v.getCameraOrbit();
                  console.info('PetMetrics stage=inspect_test controls='+v.cameraControls+' theta='+Math.round(o.theta*180/Math.PI)+' radius='+o.radius.toFixed(2));},1500);})()
                """)
            }
            return
        }
        if let raw = Self.argument(after: "-demoTap"), let height = Double(raw) {
            Task { @MainActor [weak self] in
                try? await Task.sleep(nanoseconds: 800_000_000)
                self?.tapped(at: height)
            }
            return
        }
        if let raw = Self.argument(after: "-demoMusic") {
            let parts = raw.split(separator: "|").map(String.init)
            let song = PetSong(title: parts.first ?? raw, artist: parts.count > 1 ? parts[1] : nil, album: nil, genre: "Pop", year: nil)
            Task { @MainActor [weak self] in
                try? await Task.sleep(nanoseconds: 800_000_000)
                guard let self else { return }
                self.musicSongKey = song.key
                NSLog("KittyPetBridge music song=demo")
                self.play(.groove, line: PetMusic.intro(song, name: self.name), byUser: false)
            }
            return
        }
        // Máy ảo CI (0.5.0): nói nhiều câu nối nhau, câu sau chờ Kitty nói xong câu trước ("dạy chiêu||đúng rồi").
        if let raw = Self.argument(after: "-demoSaySeq") {
            let parts = raw.components(separatedBy: "||")
            Task { @MainActor [weak self] in
                try? await Task.sleep(nanoseconds: 800_000_000)
                for part in parts {
                    guard let self else { return }
                    await self.send(part)
                    try? await Task.sleep(nanoseconds: 1_500_000_000)
                    var waited = 0
                    while self.voice.speaking || Date() < self.mouthUntil, waited < 60 {
                        try? await Task.sleep(nanoseconds: 250_000_000)
                        waited += 1
                    }
                }
            }
            return
        }
        if let said = Self.argument(after: "-demoSay") {
            Task { @MainActor [weak self] in
                try? await Task.sleep(nanoseconds: 800_000_000)
                await self?.send(said)
            }
            return
        }
        if intro() { return }
        if welcomeBack() { return }
        greet()
    }

    // MARK: - Lời chào lần đầu sau khi cài (23/12/2026, chủ dự án: "Chỉ một lần duy nhất sau cài đặt run home")

    /// Kitty tự giới thiệu và hỏi cách gọi, nam hay nữ, mấy tuổi; chỉ một lần. true = đã chào.
    /// Máy ảo CI: chạy khi có cờ -demoIntro "câu trả lời"; các cờ demo khác bỏ qua lời chào để ảnh chụp không đổi.
    private func intro() -> Bool {
        let demoAnswer = Self.argument(after: "-demoIntro")
        let otherDemo = CommandLine.arguments.contains { $0.hasPrefix("-demo") && $0 != "-demoAwake" && $0 != "-demoIntro" }
        guard demoAnswer != nil || (!PetAddress.introDone && !otherDemo) else { return false }
        PetAddress.markIntroDone()
        UserDefaults.standard.set(Date().timeIntervalSince1970, forKey: Self.lastSeenKey)
        introAsks = 2
        NSLog("KittyPetBridge intro asked")
        // Câu này nói nguyên văn ("Sen" ở đây là một gợi ý cách gọi), không thay chữ.
        let line = "Chào bạn, mình là \(name)! Từ nay mình sẽ là người bạn AI của bạn, chúng mình sẽ cùng học, chơi, giải trí và làm việc cùng nhau. "
            + "Mình xin giới thiệu, mình là \(name). Bạn muốn mình gọi bạn thế nào nè? Gọi tên bạn, Boss, Sen hay Công chúa đều được. "
            + "Bạn là nam hay nữ, năm nay bao nhiêu tuổi?"
        play(.hello, line: line, byUser: false, address: false)
        answerAfterSpeech(demo: demoAnswer)
        return true
    }

    /// Kitty nói xong thì tự mở Mic nghe câu trả lời (máy ảo CI: gửi câu trả lời mẫu).
    private func answerAfterSpeech(demo: String?) {
        Task { @MainActor [weak self] in
            try? await Task.sleep(nanoseconds: 1_200_000_000)
            var waited = 0
            while let self, self.voice.speaking || Date() < self.mouthUntil, waited < 60 {
                try? await Task.sleep(nanoseconds: 500_000_000)
                waited += 1
            }
            guard let self, self.active, self.introAsks > 0 else { return }
            if let demo { await self.send(demo) } else if !self.voice.listening && !self.conversing { self.listen() }
        }
    }

    /// Chủ trả lời lời chào lần đầu: nhớ cách gọi, giới tính, tuổi. false = câu không phải câu trả lời (để Kitty trả lời như thường).
    private func handleIntroAnswer(_ text: String) -> Bool {
        let n = PetBrain.normalize(text)
        // Câu hỏi hay câu ra lệnh cho Kitty ("Kitty nhảy đi") không phải câu trả lời.
        if text.contains("?") || n.split(separator: " ").contains(where: { $0 == "kitty" || $0 == Substring(PetBrain.normalize(name)) }) {
            introAsks = 0
            return false
        }
        let answer = PetAddress.parseIntro(text)
        guard !answer.isEmpty else { introAsks = 0; return false }
        introAsks -= 1
        if let call = answer.call { PetAddress.setCall(call) }
        if answer.gender != .unknown { PetAddress.setGender(answer.gender) }
        if let age = answer.age { PetAddress.setAge(age) }
        NSLog("KittyPetBridge intro call=%@ gender=%@ age=%@", PetLog.user(PetAddress.call), PetLog.user(PetAddress.gender.rawValue), PetLog.user(String(PetAddress.age ?? 0)))
        let who = PetAddress.who
        var line: String
        if PetAddress.call.isEmpty {
            line = "\(name) nhớ rồi nha. Thế mình gọi bạn là gì nè?"
        } else {
            line = answer.call != nil ? "Rất vui được làm quen với \(who)! Từ giờ \(name) sẽ gọi là \(who) nha." : "\(name) nhớ rồi nha \(who)!"
            var missing: [String] = []
            if PetAddress.gender == .unknown { missing.append("là nam hay nữ") }
            if PetAddress.age == nil { missing.append("bao nhiêu tuổi") }
            if !missing.isEmpty && introAsks > 0 {
                line += " Còn \(who) \(missing.joined(separator: ", ")) nè?"
            } else {
                introAsks = 0
                line += " Muốn đổi cách gọi thì cứ nói \"gọi tớ là …\" hoặc vào Cài đặt nha."
            }
        }
        if introAsks == 0 && PetAddress.call.isEmpty { line = "\(name) gọi là bạn trước nha. Muốn đổi thì cứ nói \"gọi tớ là …\" hoặc vào Cài đặt." }
        play(.clap, line: line, byUser: false, address: false)
        if introAsks > 0 { answerAfterSpeech(demo: nil) }
        return true
    }

    func onFailure(_ message: String) {
        failure = message
        ready = false
    }

    /// App hiện/ẩn. Ẩn thì dừng vẽ, dừng nói, tắt Mic, trả độ sáng màn hình (không chạy ngầm).
    func setActive(_ value: Bool) {
        guard active != value else { return }
        active = value
        web?.setActive(value)
        if !value {
            conversing = false
            PetLookup.shared.stop()
            voice.stopAll()
            mouthUntil = .distantPast
            restoreBrightness()
            shake.stop()
            UserDefaults.standard.set(Date().timeIntervalSince1970, forKey: Self.lastSeenKey)
        } else {
            lastInteraction = Date()
            if ready {
                shake.start()
                _ = welcomeBack()
            }
        }
    }

    nonisolated static func argument(after flag: String) -> String? {
        let args = CommandLine.arguments
        guard let i = args.firstIndex(of: flag), i + 1 < args.count else { return nil }
        return args[i + 1]
    }

    // MARK: - Lời chào khi mở Home (port HomeGreeting.kt 21/12/2026)

    private func greet() {
        if Self.isSleepHour() {
            goToSleep()
            pushPet("\(name) đang ngủ, Sen chạm để đánh thức nhé.", speak: false)
            return
        }
        let defaults = UserDefaults.standard
        let today = PetBrain.date()
        var opens = defaults.string(forKey: "greet_day") == today ? defaults.integer(forKey: "greet_opens") : 0
        opens += 1
        defaults.set(today, forKey: "greet_day")
        defaults.set(opens, forKey: "greet_opens")
        let hour = Calendar.current.component(.hour, from: Date())
        // Sen hay ghé giờ này (ít nhất 3 ngày trong tuần): chào theo thói quen, mỗi khung giờ nhắc lại sau 14 ngày.
        if let habit = memory.noteVisit() {
            memory.markSuggested(hour: habit)
            let who = "Sen"  // PetAddress thay bằng cách gọi chủ đã chọn khi Kitty nói.
            NSLog("KittyPetBridge memory habit=%d", habit)
            play(.clap, line: "Giờ này \(who) hay ghé chơi với \(name) nè! \(name) chờ sẵn rồi.", byUser: false)
            return
        }
        // 0.5.0 (24/12/2026): lần mở đầu tiên trong ngày dùng điều Kitty đã học.
        if opens == 1, let line = learnedGreeting() {
            play(line.0, line: line.1, byUser: false, address: line.2)
            return
        }
        let options: [(PetAction, String)]
        if opens == 1 {
            options = [(.hello, "{pet}, chào Sen! Hôm nay Sen muốn {pet} nhảy múa, kể chuyện hay tâm sự nào? Vui quá!")]
        } else if opens >= 4 {
            options = [(.clap, "Sen ghé {pet} nhiều quá, {pet} vui ghê!"), (.thanks, "Lại là Sen! {pet} cảm ơn Sen đã ghé thăm nha.")]
        } else if hour < 11 {
            options = [(.stretch, "Lại tìm {pet} à? Sáng nay mình chơi gì nào?"), (.eat, "{pet} vừa ăn sáng xong, no căng bụng luôn! Sen ăn sáng chưa?")]
        } else if hour < 14 {
            options = [(.stretch, "Trưa rồi, {pet} buồn ngủ quá, oáp…"), (.eat, "Trưa rồi Sen ăn cơm chưa? {pet} ăn no rồi nè!")]
        } else if hour < 18 {
            options = [(.dance, "Sen quay lại rồi! Chiều nay {pet} hơi buồn, chơi với {pet} nha?"), (.think, "{pet} đang nghĩ xem chiều nay mình chơi gì ta…")]
        } else {
            options = [(.thanks, "Tối rồi, Sen có mệt không? Kể {pet} nghe chuyện hôm nay đi."), (.clap, "{pet} chờ Sen cả buổi tối nè, vui quá!")]
        }
        let choice = pickOption("greet", options)
        play(choice.0, line: choice.1.replacingOccurrences(of: "{pet}", with: name), byUser: false)
    }

    /// Câu chào từ trí nhớ: mốc ngày chơi cùng, câu chào chủ dạy, hôm qua chủ buồn, giờ này chủ hay buồn.
    /// Phần tử thứ ba: có thay chữ "Sen" bằng cách gọi chủ không (câu chủ dạy thì nói nguyên văn).
    private func learnedGreeting() -> (PetAction, String, Bool)? {
        let days = memory.daysTogether
        if [3, 7, 14, 30, 100, 365].contains(days) {
            NSLog("KittyPetBridge bond days=%ld level=%ld", days, memory.bondLevel)
            return (.excited, "Hôm nay là ngày thứ \(days) mình chơi cùng nhau đó Sen! \(name) giờ là \(memory.bondName) của Sen rồi.", true)
        }
        if let taught = memory.greeting {
            NSLog("KittyPetBridge greeting used=taught")
            return (.hello, taught, false)
        }
        if memory.sadYesterday() {
            return (.thanks, "Hôm qua Sen có vẻ buồn. Hôm nay Sen thấy đỡ hơn chưa? \(name) ở đây với Sen nè.", true)
        }
        if memory.usuallySad() {
            return (.thanks, "Giờ này Sen hay mệt lắm, \(name) ở đây cùng Sen nha.", true)
        }
        return nil
    }

    private func pickOption<T>(_ key: String, _ options: [T]) -> T {
        guard options.count > 1 else { return options[0] }
        let choices = options.indices.filter { $0 != lastPick[key] }
        let index = choices.randomElement() ?? 0
        lastPick[key] = index
        return options[index]
    }

    // MARK: - Nhận thức (23/12/2026, chủ dự án: "tích hợp thêm một số action biểu cảm nữa để kitty có thể nhận thức")

    /// Sen quay lại sau hơn 3 tiếng (ngoài giờ ngủ): Kitty mừng rỡ chào. true = đã chào.
    private func welcomeBack() -> Bool {
        let defaults = UserDefaults.standard
        let last = defaults.double(forKey: Self.lastSeenKey)
        defaults.set(Date().timeIntervalSince1970, forKey: Self.lastSeenKey)
        guard last > 0, Date().timeIntervalSince1970 - last > 3 * 3600, !Self.isSleepHour() else { return false }
        let hours = Int((Date().timeIntervalSince1970 - last) / 3600)
        NSLog("KittyPetBridge aware kind=welcome hours=%ld", hours)
        let who = "Sen"  // PetAddress thay bằng cách gọi chủ đã chọn khi Kitty nói.
        let line = hours >= 24 ? "\(who) đi đâu lâu quá vậy! \(name) nhớ \(who) ghê luôn!"
            : pickOption("welcome", ["\(who) về rồi! \(name) chờ \(who) mấy tiếng liền đó!", "A, \(who) đây rồi! \(name) nhớ \(who) quá!"])
        play(.excited, line: line, byUser: false)
        return true
    }

    /// Lắc máy mạnh: Kitty chóng mặt (mỗi 8 giây tối đa một lần).
    private func shaken() {
        guard ready, active, !dimmed, Date().timeIntervalSince(lastShake) > 8 else { return }
        lastShake = Date()
        NSLog("KittyPetBridge aware kind=shake")
        play(.dizzy)
    }

    /// Kitty để ý xung quanh khi rảnh: cắm sạc, pin yếu, khuya, lâu không ai chơi. true = vừa làm một biểu cảm.
    private func aware() -> Bool {
        guard !busy, !sleeping, !voice.speaking, !voice.listening, !thinking, !inspect else { return false }
        let now = Date()
        let device = UIDevice.current
        let state = device.batteryState
        if state != lastBatteryState {
            let was = lastBatteryState
            lastBatteryState = state
            if was == .unplugged && (state == .charging || state == .full) {
                NSLog("KittyPetBridge aware kind=charging")
                play(.thanks, line: "Cảm ơn Sen cắm sạc, \(name) khỏe lại rồi nè!", byUser: false)
                return true
            }
        }
        if state == .unplugged, device.batteryLevel >= 0, device.batteryLevel < 0.2, now.timeIntervalSince(lastBatteryTalk) > 1800 {
            lastBatteryTalk = now
            NSLog("KittyPetBridge aware kind=battery")
            play(.tired, byUser: false)
            return true
        }
        let hour = Calendar.current.component(.hour, from: now)
        let today = PetBrain.date(now)
        if (21..<23).contains(hour), UserDefaults.standard.string(forKey: "yawn_day") != today {
            UserDefaults.standard.set(today, forKey: "yawn_day")
            NSLog("KittyPetBridge aware kind=late")
            play(.yawn, byUser: false)
            return true
        }
        if Self.autoPlay, now.timeIntervalSince(lastUserAt) > 240, now.timeIntervalSince(lastBored) > 900 {
            lastBored = now
            NSLog("KittyPetBridge aware kind=bored")
            play(.bored, byUser: false)
            return true
        }
        return false
    }

    // MARK: - Động tác

    /// Làm một động tác. Luôn cắt ngay việc đang làm (token mới), không xếp hàng.
    /// `line`: câu Pet nói; nil = câu có sẵn của động tác; "" = không nói.
    /// `then`: động tác nối tiếp (chiêu hay động tác đã lên cấp 3 trở lên).
    func play(_ action: PetAction, line: String? = nil, byUser: Bool = true, address: Bool = true, then encore: PetAction? = nil) {
        if byUser { touch() }
        undim()
        token += 1
        sleeping = false
        busy = true
        currentAction = action
        setEffect(action.effect)
        let text = line ?? pickOption(action.rawValue, action.lines).replacingOccurrences(of: "{pet}", with: name)
        if !text.isEmpty { pushPet(text, speak: true, address: address) } else { voice.stopSpeaking(); mouthUntil = .distantPast }
        run(action.steps + (encore?.steps ?? []), index: 0, token: token)
    }

    /// Pet nói một câu dài (trả lời chat) bằng động tác nói chuyện, rồi về đứng yên.
    private func talkPose(seconds: Double) {
        token += 1
        sleeping = false
        busy = true
        currentAction = nil
        setEffect(nil)
        run([PetStep(clip: .talk, loop: true, hold: seconds)], index: 0, token: token)
    }

    private func run(_ steps: [PetStep], index: Int, token mine: Int) {
        guard mine == token else { return }
        guard index < steps.count else {
            busy = false
            currentAction = nil
            setEffect(nil)
            present(PetStep(clip: .idle, loop: true))
            nextIdleGap = Double.random(in: 18...35)
            return
        }
        let step = steps[index]
        present(step)
        let wait = UInt64((step.duration + 0.08) * 1_000_000_000)
        Task { @MainActor [weak self] in
            try? await Task.sleep(nanoseconds: wait)
            self?.run(steps, index: index + 1, token: mine)
        }
    }

    private func goToSleep() {
        token += 1
        sleeping = true
        busy = false
        currentAction = nil
        setEffect(.zzz)
        present(PetStep(clip: .sleep, loop: true, speed: 0.65, sleepFace: true))
    }

    private func setEffect(_ value: PetEffect?) {
        if value != nil { effectStarted = Date() }
        withAnimation(.easeInOut(duration: 0.25)) { effect = value }
    }

    private func touch() { lastInteraction = Date(); lastUserAt = Date() }

    // MARK: - Chạm

    /// Chạm Pet: cắt ngay việc đang làm và thể hiện cảm xúc theo chỗ chạm và cách chạm (iOS Demo 22/12/2026, chủ dự án:
    /// "thêm các cảm xúc khi chạm vào pet"). `at`: độ cao chỗ chạm trên Pet (0 = chân, 1 = đỉnh đầu), nil = không rõ.
    func tapped(at height: Double? = nil) {
        UIImpactFeedbackGenerator(style: .soft).impactOccurred()
        PetLookup.shared.stop()  // chạm là dừng ngay, kể cả đang hát
        if undim() { return }
        // Chạm cắt ngay động tác đang làm (không xếp hàng); ghi lại để bài thử kiểm.
        if busy, let doing = currentAction { NSLog("KittyPetBridge touch interrupt action=%@", doing.rawValue) }
        touch()
        let now = Date()
        recentTaps = recentTaps.filter { now.timeIntervalSince($0) < 8 } + [now]
        if sleeping {
            play(.hello, line: pickOption("wake", ["Ơ… Sen gọi \(name) hả?", "Oáp… \(name) dậy rồi nè!"]))
            return
        }
        if recentTaps.count >= 10 {
            recentTaps.removeAll()
            upsetUntil = now.addingTimeInterval(25)
            play(.cry, line: pickOption("tapcry", ["Huhu, Sen bắt nạt \(name)…", "Oa oa, chọc tớ hoài, tớ khóc đây nè!"]))
            return
        }
        if recentTaps.count == 6 {
            upsetUntil = now.addingTimeInterval(25)
            play(.angry, line: pickOption("tapangry", ["Hứ! Sen chọc \(name) hoài, \(name) giận rồi đó!", "Hừm! Đủ rồi nha Sen!"]))
            return
        }
        if recentTaps.count > 6 { return }   // đang giận: chạm thêm chưa làm gì, chạm tới lần 10 thì khóc
        if now < upsetUntil && recentTaps.count <= 2 {
            upsetUntil = .distantPast
            play(.thanks, line: pickOption("makeup", ["Thôi, \(name) hết giận rồi. Thương Sen!", "Hứ… thôi được rồi, làm hòa nha Sen!"]))
            return
        }
        let region: String
        switch height {
        case let h? where h >= 0.5: region = "head"
        case let h? where h >= 0.18: region = "belly"
        case .some: region = "feet"
        case nil: region = "any"
        }
        let choices: [(PetAction, [String])]
        switch region {
        case "head":
            choices = [(.thanks, ["Sen xoa đầu tớ hả, thích quá!", "Gừ gừ… êm ghê!"]),
                       (.laugh, ["Hi hi, xoa nữa đi Sen!", "Đầu tớ mềm không Sen?"])]
        case "belly":
            choices = [(.laugh, ["Á, nhột bụng!", "Hi hi, đừng cù bụng tớ mà!"]),
                       (.clap, ["Bụng tớ tròn vo nè!"])]
        case "feet":
            choices = [(.groove, ["Ui, chân tớ! Nhún nhún nè!"]),
                       (.stretch, ["Chân tớ hơi mỏi, duỗi chút nha."])]
        default:
            choices = [(.hello, ["Hi Sen!", "\(name) đây nè!"]), (.laugh, ["Hi hi, nhột quá!"]),
                       (.clap, ["Yeah! Vui quá!"]), (.dance, ["Nhảy với \(name) không Sen?"]), (.thanks, ["Thương Sen ghê!"])]
        }
        let pick = pickOption("tap\(region)", choices.map { $0.0.rawValue })
        let choice = choices.first { $0.0.rawValue == pick } ?? choices[0]
        NSLog("KittyPetBridge touch region=%@ action=%@", region, choice.0.rawValue)
        play(choice.0, line: pickOption("tapline\(region)\(pick)", choice.1))
    }

    func longPressed() {
        UIImpactFeedbackGenerator(style: .medium).impactOccurred()
        if undim() { return }
        play(.laugh, line: pickOption("tickle", ["Nhột quá, hi hi hi!", "Á á, Sen đừng cù tớ mà!"]))
    }

    // MARK: - Xoay 360 và zoom

    func toggleInspect() {
        touch()
        inspect.toggle()
        resend()
        if inspect {
            pushPet("Sen kéo để xoay \(name), chụm hai ngón để phóng to nhé.", speak: false)
        } else {
            web?.run("(function(){var v=document.getElementById('pet'); if(v){v.cameraOrbit='0deg 76deg 2.8m'; v.cameraTarget='0m 0.45m 0m';}})()")
        }
    }

    // MARK: - Gửi sang trang 3D

    private var lastState: [String: Any]?

    private func present(_ step: PetStep) {
        version += 1
        currentStep = step
        let state = makeState(step)
        lastState = state
        NSLog("KittyPetBridge present clip=%@ version=%ld", step.clip.rawValue, version)
        web?.send(state)
    }

    private func makeState(_ step: PetStep) -> [String: Any] {
        var jaw = step.clip.jaw
        let talking = voice.speaking || Date() < mouthUntil
        if talking && jaw == "JawRest" && !step.sleepFace { jaw = "MouthTalk" }
        return ["clip": step.clip.rawValue, "speed": step.speed, "loop": step.loop, "version": version,
                "jaw": jaw, "jawSpeed": step.speed, "room": true, "inspect": inspect,
                "skin": step.sleepFace ? "sleep" : skin, "wear": PetWear.stored]
    }

    /// Gửi lại trạng thái hiện tại (cùng version: thân không chạy lại, chỉ đổi hàm hoặc chế độ xoay).
    private func resend() {
        guard let step = currentStep else { return }
        let state = makeState(step)
        lastState = state
        web?.send(state)
    }

    private func refreshJaw() { resend() }

    /// Đồ mặc vừa đổi trong hộp Trang trí: gửi lại trạng thái (thân không chạy lại).
    func refreshWear() { resend() }

    func setSkin(_ value: String) {
        skin = value
        resend()
    }

    /// Trang 3D vừa nạp lại (đổi Pet, đổi chất lượng): gửi lại trạng thái.
    func replayLast() { if let state = lastState { web?.send(state) } }

    // MARK: - Nói chuyện

    // Chữ thoại (24/12/2026, chủ dự án: "text thoại hiển thị góc trái màn hình, chữ không nền,
    // tự động xóa câu thoại sau 2 giây chạy"): mỗi câu tự xóa 2 giây sau khi Kitty nói xong.

    private func pushUser(_ text: String) {
        let line = TalkLine(fromUser: true, text: text)
        talk = Array((talk + [line]).suffix(2))
        // Câu của chủ đã nói xong lúc hiện lên: tự xóa sau 2 giây.
        Task { @MainActor [weak self] in
            try? await Task.sleep(nanoseconds: 2_000_000_000)
            self?.talk.removeAll { $0.id == line.id }
        }
    }

    /// Xóa câu của Kitty 2 giây sau khi Kitty nói xong (giọng và miệng).
    private func expire(_ id: UUID) {
        Task { @MainActor [weak self] in
            try? await Task.sleep(nanoseconds: 400_000_000)
            var waited = 0
            while let self, self.voice.speaking || Date() < self.mouthUntil, waited < 240 {
                try? await Task.sleep(nanoseconds: 250_000_000)
                waited += 1
            }
            try? await Task.sleep(nanoseconds: 2_000_000_000)
            guard let self, let index = self.talk.firstIndex(where: { $0.id == id }) else { return }
            self.talk.removeFirst(index + 1)
        }
    }

    /// address: thay chữ "Sen" bằng cách gọi chủ đã chọn (23/12/2026, không mặc định gọi "Sen").
    func pushPet(_ text: String, speak: Bool, address: Bool = true) {
        let trimmed = text.trimmingCharacters(in: .whitespacesAndNewlines)
        let clean = address ? PetAddress.apply(trimmed) : trimmed
        guard !clean.isEmpty else { return }
        if talk.last?.fromUser == false && talk.last?.text == clean {
            // Không lặp lại đúng câu vừa nói.
        } else {
            // Câu mới của Kitty thay câu cũ của Kitty; câu của chủ (nếu còn) đứng trên.
            talk = Array((talk.filter(\.fromUser) + [TalkLine(fromUser: false, text: clean)]).suffix(2))
        }
        if speak && active { voice.speak(clean) }
        moveMouth(for: clean, voiced: speak && active && PetVoice.enabled)
        if let last = talk.last, !last.fromUser { expire(last.id) }
    }

    /// Giọng đọc bật: mấp máy ngay trong lúc chờ máy bắt đầu đọc, phần còn lại theo giọng thật.
    /// Giọng đọc tắt: mấp máy theo độ dài câu (khoảng 14 chữ mỗi giây), tối đa 7 giây.
    private func moveMouth(for text: String, voiced: Bool) {
        let seconds = voiced ? 1.0 : min(7, max(1.2, Double(text.count) / 14))
        mouthUntil = Date().addingTimeInterval(seconds)
        mouthToken += 1
        let mine = mouthToken
        resend()
        Task { @MainActor [weak self] in
            try? await Task.sleep(nanoseconds: UInt64(seconds * 1_000_000_000) + 50_000_000)
            guard let self, self.mouthToken == mine else { return }
            self.resend()
        }
    }

    /// Sen nhắn chữ hoặc nói: PyinccCore AI trả lời, Pet làm động tác và nói.
    func send(_ raw: String) async {
        let text = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !text.isEmpty else { return }
        touch()
        undim()
        PetLookup.shared.stop()  // Sen nói câu mới thì thôi hát, Kitty không nói chồng lên nhạc
        pushUser(text)
        if introAsks > 0, handleIntroAnswer(text) { return }
        let normalized = PetBrain.normalize(text)
        memory.noteTopic(normalized)
        memory.addDiary(fromUser: true, text)
        if let mood = Self.mood(normalized) { memory.noteMood(mood) }
        thinking = true
        let reply = await brain.respond(to: text, name: name)
        thinking = false
        NSLog("KittyPetBridge brain source=%@", reply.source.rawValue)
        var said = reply.text
        if let action = reply.action {
            var encore = reply.encore
            // Chỉ đếm động tác Sen bảo bằng lời ("Kitty nhảy đi"), không đếm cảm xúc Kitty tự chọn.
            if reply.source == .command, reply.command == nil {
                memory.noteAction(action)
                // 0.5.0: tập nhiều ngày thì lên cấp; cấp 3 trở lên làm thêm một động tác nối tiếp.
                let skill = memory.practice(action)
                NSLog("KittyPetBridge skill action=%@ level=%ld", action.rawValue, skill.level)
                if skill.leveledUp { said += " \(action.title) của \(name) lên cấp \(skill.level) rồi nè!" }
                if skill.level >= 3, encore == nil { encore = action == .clap ? .excited : .clap }
            }
            play(action, line: "", byUser: true, then: encore)
        } else {
            talkPose(seconds: min(8, max(2.5, Double(said.count) / 14)))
        }
        pushPet(said, speak: true)
        memory.addDiary(fromUser: false, PetAddress.apply(said))
        // Kitty đi ngủ hay rời app để mở trang khác: thôi nghe.
        if reply.action == .sleep { conversing = false }
        if case .openLink? = reply.command { conversing = false }
        if case .playSong? = reply.command { conversing = false }  // Mic không nghe lẫn tiếng nhạc
        if let command = reply.command { perform(command) }
    }

    /// Câu chủ nói là buồn hay vui (để Kitty biết giờ nào chủ hay buồn).
    nonisolated static func mood(_ n: String) -> String? {
        if PetBrain.has(n, ["buon", "met qua", "met moi", "dang met", "chan qua", "chan nan", "co don", "muon khoc", "stress", "ap luc", "that tinh"]) { return "sad" }
        if PetBrain.has(n, ["vui qua", "vui ghe", "hanh phuc", "tuyet voi", "dau roi", "thang roi"]) { return "happy" }
        return nil
    }

    /// Chủ chọn trên lời giải thích Mic.
    func answerMic(allow: Bool) {
        askMic = false
        if allow {
            NSLog("KittyPetBridge mic explained=allow")
            // Không gọi lại listen(): quyền chưa được iPhone hỏi nên thẻ giải thích sẽ mở lại mãi.
            touch()
            undim()
            PetLookup.shared.stop()
            startTalk()
        } else {
            NSLog("KittyPetBridge mic explained=later")
            // Ô nhắn chữ chỉ hiện khi tắt "Pet nói thành tiếng" (24/12/2026).
            pushPet(PetVoice.enabled ? "Không sao nha. Lúc nào muốn nói thì Sen bấm Mic. Muốn gõ chữ thì vào Cài đặt tắt Pet nói thành tiếng."
                                     : "Không sao, Sen gõ chữ ở ô bên dưới cũng được nha. Lúc nào muốn nói thì bấm Mic.", speak: true)
        }
    }

    /// Bấm Mic: bắt đầu nói chuyện bằng giọng. Bấm lại khi đang nghe: gửi câu đã nghe (hoặc dừng nếu chưa nghe được gì)
    /// và tắt chế độ nói chuyện. Chủ dự án 24/12/2026: "mic sẽ tắt sau 5 giây nếu không voice".
    func listen() {
        touch()
        undim()
        PetLookup.shared.stop()
        if voice.listening || conversing {
            conversing = false
            if voice.listening { voice.heard.isEmpty ? voice.cancelListening() : voice.stopListening() }
            NSLog("KittyPetBridge talk mode=off by=tap")
            return
        }
        // Lần đầu dùng Mic: giải thích trước, chủ đồng ý rồi iPhone mới hỏi quyền.
        if voice.needsPermissionPrompt { askMic = true; NSLog("KittyPetBridge mic explain=shown"); return }
        startTalk()
    }

    /// Bật chế độ nói chuyện. Lượt nghe đầu tiên sẽ xin quyền nếu iPhone chưa hỏi.
    private func startTalk() {
        conversing = true
        NSLog("KittyPetBridge talk mode=on")
        listenTurn()
    }

    private func listenTurn() {
        guard conversing, active, !sleeping else { conversing = false; return }
        voice.startListening(done: { [weak self] text in
            guard let self else { return }
            if text.isEmpty {
                // Im 5 giây: tắt Mic, không hỏi lại.
                let wasTalking = self.conversing
                self.conversing = false
                NSLog("KittyPetBridge talk mode=off by=silence")
                if wasTalking { self.pushPet("\(self.name) tắt Mic nha. Muốn nói tiếp thì Sen bấm Mic.", speak: false) }
            } else {
                Task { @MainActor in
                    await self.send(text)
                    self.nextTurn()
                }
            }
        }, failed: { [weak self] message in
            self?.conversing = false
            self?.play(.sorry, line: message)
        })
    }

    /// Kitty nói xong (giọng và miệng) thì mở Mic lượt tiếp, nếu vẫn đang nói chuyện.
    private func nextTurn() {
        guard conversing else { return }
        Task { @MainActor [weak self] in
            try? await Task.sleep(nanoseconds: 500_000_000)
            var waited = 0
            while let self, self.voice.speaking || Date() < self.mouthUntil, waited < 120 {
                try? await Task.sleep(nanoseconds: 250_000_000)
                waited += 1
            }
            guard let self, self.conversing else { return }
            guard self.active, !self.sleeping, !self.voice.listening else { self.conversing = false; return }
            self.listenTurn()
        }
    }

    // MARK: - Lệnh máy

    private func perform(_ command: DeviceCommand) {
        switch command {
        case let .playSong(song):
            Task { @MainActor [weak self] in
                // Kitty giới thiệu xong mới phát nhạc, không nói chồng lên tiếng hát.
                try? await Task.sleep(nanoseconds: 800_000_000)
                var waited = 0
                while let self, self.voice.speaking || Date() < self.mouthUntil, waited < 60 {
                    try? await Task.sleep(nanoseconds: 250_000_000); waited += 1
                }
                guard let self, self.active else { return }
                PetLookup.shared.onFinished = { [weak self] in
                    guard let self, self.active else { return }
                    self.play(.clap, line: "Hay quá! Muốn nghe bài khác thì Sen nói \"Kitty hát bài\" rồi tên bài nha.", byUser: false)
                }
                PetLookup.shared.play(song)
                // Nhảy theo nhạc suốt 30 giây (5 lượt nhảy); Sen chạm là dừng cả nhạc lẫn động tác.
                self.token += 1
                self.sleeping = false
                self.busy = true
                self.currentAction = .dance
                self.setEffect(.notes)
                self.run(Array(repeating: PetAction.dance.steps, count: 5).flatMap { $0 }, index: 0, token: self.token)
            }
        case let .openLink(target, app, web):
            Task { @MainActor [weak self] in
                // Cho Kitty nói xong câu (tối đa ~5 giây) rồi mới rời app, để Sen nghe trọn và miệng không bị cắt ngang.
                try? await Task.sleep(nanoseconds: 1_200_000_000)
                var waited = 0
                while let self, self.voice.speaking, waited < 38 {
                    try? await Task.sleep(nanoseconds: 100_000_000); waited += 1
                }
                // Thử mở app trước; máy không có app thì mở trang web.
                if let app, await UIApplication.shared.open(app) {
                    NSLog("KittyPetBridge openLink app=%@", target); return
                }
                let ok = await UIApplication.shared.open(web)
                NSLog("KittyPetBridge openLink web=%@ host=%@ ok=%@", target, web.host ?? "", ok ? "yes" : "no")
                if !ok { self?.pushPet("\(self?.name ?? "Kitty") chưa mở được \(target). Sen thử lại sau nhé.", speak: true) }
            }
        case let .wear(item, on, color):
            let defaults = UserDefaults.standard
            var raw = defaults.string(forKey: PetWear.storageKey) ?? ""
            if let item, let wear = PetWear(rawValue: item) {
                raw = PetWear.set(wear, on: on, color: color.flatMap(PetWearColor.init(rawValue:)), in: raw)
            } else if !on {
                raw = ""
            }
            defaults.set(raw, forKey: PetWear.storageKey)
            NSLog("KittyPetBridge wear voice item=%@ on=%@ color=%@ now=%@", item ?? "all", on ? "yes" : "no", color ?? "keep", raw.isEmpty ? "none" : raw)
            refreshWear()
        case .openSettings:
            if let url = URL(string: UIApplication.openSettingsURLString) { UIApplication.shared.open(url) }
        case .screenOff:
            Task { @MainActor [weak self] in
                try? await Task.sleep(nanoseconds: 3_500_000_000)
                self?.dim()
            }
        case let .brightness(up):
            let screen = UIScreen.main
            screen.brightness = min(1, max(0.05, screen.brightness + (up ? 0.25 : -0.25)))
        case let .torch(on):
            guard let device = AVCaptureDevice.default(for: .video), device.hasTorch else {
                pushPet("Máy này không có đèn pin để \(name) bật.", speak: true); return
            }
            do {
                try device.lockForConfiguration()
                device.torchMode = on ? .on : .off
                device.unlockForConfiguration()
            } catch {
                pushPet("\(name) chưa bật được đèn pin, Sen bật trong Trung tâm điều khiển nhé.", speak: true)
            }
        case let .timer(minutes):
            let end = Date().addingTimeInterval(Double(minutes) * 60)
            timerEnd = end
            Task { @MainActor [weak self] in
                while let self, let target = self.timerEnd, target == end {
                    if Date() >= end {
                        self.timerEnd = nil
                        if self.active { self.play(.clap, line: "Hết \(minutes) phút rồi Sen ơi!") }
                        return
                    }
                    try? await Task.sleep(nanoseconds: 1_000_000_000)
                }
            }
        }
    }

    func cancelTimer() { timerEnd = nil }

    /// "Tắt màn hình": iOS không cho app tắt hay khóa màn hình. Kitty ngủ, app giảm sáng thấp nhất và phủ đen;
    /// máy vẫn tự khóa theo cài đặt Khóa tự động. Chạm là sáng lại.
    private func dim() {
        guard active else { return }
        if savedBrightness == nil { savedBrightness = UIScreen.main.brightness }
        UIScreen.main.brightness = 0
        goToSleep()
        withAnimation(.easeInOut(duration: 0.6)) { dimmed = true }
    }

    @discardableResult
    private func undim() -> Bool {
        guard dimmed else { return false }
        restoreBrightness()
        withAnimation(.easeInOut(duration: 0.3)) { dimmed = false }
        play(.stretch, line: "Oáp, \(name) dậy rồi nè!", byUser: false)
        return true
    }

    private func restoreBrightness() {
        if let value = savedBrightness { UIScreen.main.brightness = value }
        savedBrightness = nil
        if dimmed { dimmed = false }
    }

    // MARK: - Vòng tự chơi (chỉ khi app đang mở)

    /// Sen đang nghe nhạc (app khác phát): sau 4 giây Kitty nhún nhẹ và giới thiệu ngắn bài hát (một lần mỗi bài),
    /// sau đó cứ khoảng 40 giây nhún nhẹ một lần, không nói. true = đang có nhạc (Pet không tự chơi động tác khác).
    private func followMusic() -> Bool {
        guard PetMusic.otherAudioPlaying else {
            musicSince = nil; musicSongKey = nil
            return false
        }
        let now = Date()
        if musicSince == nil { musicSince = now }
        guard let since = musicSince, now.timeIntervalSince(since) >= 4, !busy, !sleeping, !voice.speaking,
              !voice.listening, !thinking, !inspect else { return true }
        let song = PetMusic.current()
        let key = song?.key ?? "?"
        if musicSongKey != key {
            musicSongKey = key
            lastGroove = now
            NSLog("KittyPetBridge music song=%@", song == nil ? "unknown" : "known")
            play(.groove, line: PetMusic.intro(song, name: name), byUser: false)
            if let song, PetCloudAI.shared.usable {
                let question = "Giới thiệu thật ngắn, một câu, về bài hát \"\(song.title)\"" + (song.artist.map { " của \($0)" } ?? "") + "."
                Task { @MainActor [weak self] in
                    guard let self, let more = await PetCloudAI.shared.answer(question, name: self.name) else { return }
                    if self.musicSongKey == key && !self.voice.listening { self.pushPet(more, speak: true) }
                }
            }
        } else if now.timeIntervalSince(lastGroove) > 40 {
            lastGroove = now
            play(.groove, line: "", byUser: false)
        }
        return true
    }

    private func startLoop() {
        guard !loopStarted else { return }
        loopStarted = true
        Task { @MainActor [weak self] in
            while let self {
                try? await Task.sleep(nanoseconds: 2_000_000_000)
                guard self.ready, self.active, !self.dimmed else { continue }
                let idle = Date().timeIntervalSince(self.lastInteraction)
                if Self.isSleepHour() {
                    if !self.sleeping && !self.busy && !self.voice.speaking && !self.voice.listening && idle >= Self.nightAwakeSeconds {
                        self.goToSleep()
                    }
                    continue
                }
                if self.sleeping && self.currentAction == nil && !Self.isSleepHour() && idle > 2 {
                    // Ra khỏi giờ ngủ: tự thức.
                    self.play(.stretch, line: "", byUser: false)
                    continue
                }
                if self.followMusic() { continue }
                if self.aware() { continue }
                if Self.autoPlay && !self.busy && !self.sleeping && !self.voice.speaking && !self.voice.listening
                    && !self.thinking && !self.inspect && idle > self.nextIdleGap {
                    self.lastInteraction = Date()
                    self.play(self.memory.idlePick(from: PetAction.idlePool) ?? PetAction.idlePool.randomElement() ?? .stretch, line: "", byUser: false)
                }
            }
        }
    }
}
