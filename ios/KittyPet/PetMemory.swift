import Foundation

/// Kitty học thói quen của Sen, lưu trên máy (23/12/2026, chủ dự án: "chú ý data cục bộ phải có theo cơ chế chức năng
/// tích lũy học hiểu thói quen").
///
/// Theo cơ chế của bản Android (PERSONAL_AI_LEARNING, HabitSuggester), gọn lại cho bản chỉ có Home và Outhome:
/// - Điều Sen kể (tên, thích, không thích, sinh nhật, "nhớ giúp tớ…") qua bộ lọc riêng tư rồi mới ghi nhớ;
///   mỗi lần Sen nhắc lại thì điều đó chắc hơn (đếm số lần), Kitty nhắc theo điều được nhắc nhiều nhất.
/// - Giờ Sen hay ghé: cùng một khung giờ ở ít nhất 3 ngày khác nhau trong 7 ngày thì Kitty chào theo thói quen,
///   mỗi khung giờ chỉ nhắc lại sau 14 ngày; giờ ngủ 23:00–06:00 không tính.
/// - Động tác Sen hay bảo và chủ đề Sen hay nói: đếm dần, Kitty tự chơi thì hay chọn động tác Sen thích.
/// Chỉ ghi khi app đang mở (không chạy nền), lưu một file trên máy (khoá bởi iPhone, không sao lưu lên iCloud),
/// không gửi đi đâu. Sen xem và xoá hết trong Cài đặt.
@MainActor
final class PetMemory: ObservableObject {
    struct Fact: Codable, Equatable, Identifiable {
        enum Kind: String, Codable, CaseIterable { case name, like, dislike, birthday, note }
        var id: String { "\(kind.rawValue):\(PetBrain.normalize(value))" }
        let kind: Kind
        var value: String
        var count: Int
        var updated: Date
    }

    /// Chiêu chủ dạy (24/12/2026, chủ dự án: "không phải hôm nay dạy pet chào, tắt máy mở lại pet không biết").
    /// Chỉ lưu sau khi chủ xác nhận ("Kitty nhớ vậy nha?" → "đúng"), theo mô hình học RAW → xác nhận → LEARNED.
    struct Trick: Codable, Equatable, Identifiable {
        var id: String { trigger }
        /// Câu chủ nói, đã bỏ dấu (để so).
        var trigger: String
        /// Câu chủ nói, giữ nguyên chữ (để hiện).
        var phrase: String
        var action: String?
        var line: String?
        var uses: Int
        var created: Date
        /// Cấp 1–5: làm càng nhiều càng lên cấp; cấp 3 trở lên làm thêm một động tác nối tiếp.
        var level: Int { min(5, 1 + uses / 3) }
    }

    /// Động tác được tập: số lần và những ngày đã tập (lên cấp theo ngày, không chỉ theo số lần).
    struct Skill: Codable, Equatable {
        var count = 0
        var days: [Int] = []
        var level: Int { min(5, 1 + days.count / 2 + count / 8) }
    }

    /// Một dòng nhật ký nói chuyện (chỉ lưu trên máy, chỉ đưa cho AI chạy trên máy).
    struct DiaryLine: Codable, Equatable {
        var day: Int
        var fromUser: Bool
        var text: String
    }

    struct Store: Codable {
        var version = 2
        var facts: [Fact] = []
        /// "ngày:giờ" (ngày tính từ 1970 theo giờ máy) mỗi khung giờ Sen ghé.
        var visits: [String] = []
        /// giờ -> ngày đã chào theo thói quen.
        var suggested: [String: Int] = [:]
        var actions: [String: Int] = [:]
        var topics: [String: Int] = [:]
        // 0.5.0 (24/12/2026): bộ não học và nhớ lâu.
        var tricks: [Trick] = []
        /// Câu chào chủ dạy ("dạy Kitty chào: …"), Kitty dùng mỗi ngày lần đầu mở app.
        var greeting: String?
        var skills: [String: Skill] = [:]
        /// Những ngày chủ mở app (số ngày từ 1970), để tính độ thân thiết.
        var daysTogether: [Int] = []
        var diary: [DiaryLine] = []
        /// "ngày:giờ:cảm xúc" mỗi lần chủ nói câu buồn hay vui, để Kitty biết giờ nào chủ hay buồn.
        var moods: [String] = []

        enum CodingKeys: String, CodingKey {
            case version, facts, visits, suggested, actions, topics, tricks, greeting, skills, daysTogether, diary, moods
        }
    }

    @Published private(set) var store = Store()

    private static let minDays = 3, windowDays = 7, quietDays = 14
    private let url: URL

    init(fileName: String = "kitty_memory.json") {
        let base = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first
            ?? FileManager.default.temporaryDirectory
        url = base.appendingPathComponent(fileName)
        if let data = try? Data(contentsOf: url), let saved = try? JSONDecoder().decode(Store.self, from: data) {
            store = saved
        }
    }

    // MARK: - Ghi nhận

    /// Một lần Sen mở Home. Trả về giờ nên chào theo thói quen, hoặc nil.
    func noteVisit(_ now: Date = Date()) -> Int? {
        let day = Self.day(now), hour = Calendar.current.component(.hour, from: now)
        let key = "\(day):\(hour)"
        if !store.visits.contains(key) { store.visits.append(key) }
        store.visits.removeAll { (Int($0.split(separator: ":").first ?? "") ?? 0) <= day - Self.quietDays }
        store.suggested = store.suggested.filter { day - $0.value < Self.quietDays }
        save()
        if PetController.isSleepHour(now) { return nil }
        let days = Set(store.visits.compactMap { item -> Int? in
            let parts = item.split(separator: ":")
            guard parts.count == 2, Int(parts[1]) == hour, let d = Int(parts[0]), d > day - Self.windowDays else { return nil }
            return d
        })
        guard days.count >= Self.minDays, store.suggested[String(hour)] == nil else { return nil }
        return hour
    }

    func markSuggested(hour: Int, now: Date = Date()) {
        store.suggested[String(hour)] = Self.day(now)
        save()
    }

    func noteAction(_ action: PetAction) {
        store.actions[action.rawValue, default: 0] += 1
        save()
    }

    func noteTopic(_ normalized: String) {
        for (topic, words) in Self.topicWords where words.contains(where: { " \(normalized) ".contains(" \($0) ") }) {
            store.topics[topic, default: 0] += 1
        }
        save()
    }

    /// Động tác Kitty tự chơi: một nửa số lần chọn động tác Sen hay bảo (nếu có trong danh sách được tự chơi).
    func idlePick(from pool: [PetAction]) -> PetAction? {
        let liked = pool.filter { (store.actions[$0.rawValue] ?? 0) >= 2 }
        if !liked.isEmpty, Bool.random() {
            return liked.max { (store.actions[$0.rawValue] ?? 0) < (store.actions[$1.rawValue] ?? 0) }
        }
        return pool.randomElement()
    }

    // MARK: - Học từ câu Sen nói

    /// Sen kể về mình: lọc riêng tư, ghi nhớ, trả câu Kitty đáp. nil = câu không có gì để học.
    func learn(original: String, normalized n: String, pet: String) -> String? {
        // Câu hỏi ("Sen thích gì?", "tớ thích không?") không phải điều để nhớ.
        if original.contains("?") || ["gi", "khong", "nao", "chua", "sao"].contains(String(n.split(separator: " ").last ?? "")) {
            return nil
        }
        // Cách gọi (23/12/2026, chủ dự án: "gọi là gì thì kệ user boss sen công chúa"): "gọi tớ là Boss" đổi cách Kitty gọi chủ.
        for phrase in ["goi to la", "goi toi la", "goi minh la", "goi em la", "goi tui la"] {
            guard let value = Self.tail(of: original, after: phrase, maxWords: 4), Self.allowed(value) else { continue }
            PetAddress.setCall(value)
            NSLog("KittyPetBridge address call=%@", PetLog.user(PetAddress.call))
            return "Ok! Từ giờ \(pet) gọi là \(PetAddress.call) nha."
        }
        // Tuổi: "tớ 25 tuổi", "năm nay tớ 25 tuổi".
        if n.hasSuffix(" tuoi"), let age = n.split(separator: " ").compactMap({ Int($0) }).last, (1...110).contains(age),
           ["to", "toi", "minh", "em", "tui"].contains(where: { " \(n) ".contains(" \($0) \(age) tuoi") }) {
            PetAddress.setAge(age)
            return "\(pet) nhớ rồi: Sen \(age) tuổi nha."
        }
        let rules: [(Fact.Kind, [String], Int)] = [
            (.note, ["nho giup to", "nho giup toi", "nho giup minh", "ghi nho giup", "kitty nho la", "nho nhe la"], 12),
            (.name, ["ten to la", "ten toi la", "ten minh la", "to ten la", "toi ten la", "minh ten la"], 4),
            (.birthday, ["sinh nhat to la", "sinh nhat toi la", "sinh nhat minh la", "sinh nhat to vao", "sinh nhat toi vao", "sinh nhat minh vao"], 6),
            (.dislike, ["to khong thich", "toi khong thich", "minh khong thich", "sen khong thich", "to ghet", "toi ghet", "minh ghet"], 8),
            (.like, ["to thich", "toi thich", "minh thich", "sen thich", "to rat thich", "toi rat thich", "minh rat thich"], 8),
        ]
        for (kind, phrases, maxWords) in rules {
            for phrase in phrases {
                guard let value = Self.tail(of: original, after: phrase, maxWords: maxWords), Self.allowed(value) else { continue }
                remember(kind, value)
                // Chưa chọn cách gọi thì Kitty gọi bằng tên.
                if kind == .name && PetAddress.call.isEmpty { PetAddress.setCall(value) }
                switch kind {
                case .name: return "Chào \(value)! \(pet) nhớ tên Sen rồi nha."
                case .like: return "\(pet) nhớ rồi: Sen thích \(value). Lần sau tớ nhắc cho Sen nha!"
                case .dislike: return "Ừm, \(pet) ghi nhớ: Sen không thích \(value)."
                case .birthday: return "Sinh nhật Sen \(value), \(pet) nhớ rồi! Hôm đó tớ chúc mừng Sen nha."
                case .note: return "\(pet) nhớ giúp Sen rồi: \(value)."
                }
            }
        }
        return nil
    }

    /// Sen hỏi Kitty nhớ gì. nil = không phải câu hỏi trí nhớ.
    func recall(normalized n: String, pet: String) -> String? {
        let has = { (phrases: [String]) in phrases.contains { " \(n) ".contains(" \($0) ") } }
        if has(["to ten gi", "toi ten gi", "minh ten gi", "ten to la gi", "ten toi la gi", "ten minh la gi", "biet ten to", "biet ten toi"]) {
            if let name = top(.name) { return "Sen tên là \(name) nè, \(pet) nhớ mà!" }
            return "\(pet) chưa biết tên Sen. Sen nói \"tên tớ là …\" để tớ nhớ nha."
        }
        if has(["to thich gi", "toi thich gi", "minh thich gi", "sen thich gi"]) {
            let likes = facts(.like).prefix(3).map(\.value)
            return likes.isEmpty ? "\(pet) chưa biết Sen thích gì. Sen kể \"tớ thích …\" đi!"
                : "Sen thích \(likes.joined(separator: ", ")) nè!"
        }
        if has(["sinh nhat to", "sinh nhat toi", "sinh nhat minh"]) && has(["khi nao", "ngay nao", "bao gio", "nho khong"]) {
            if let day = top(.birthday) { return "Sinh nhật Sen \(day) nè!" }
            return "\(pet) chưa biết sinh nhật Sen. Sen nói \"sinh nhật tớ là …\" nha."
        }
        if has(["nho gi ve to", "nho gi ve toi", "nho gi ve minh", "biet gi ve to", "biet gi ve toi", "kitty nho gi", "hoc duoc gi"]) {
            return summarySentence(pet: pet)
        }
        return nil
    }

    // MARK: - Đọc

    func facts(_ kind: Fact.Kind) -> [Fact] {
        store.facts.filter { $0.kind == kind }.sorted { $0.count != $1.count ? $0.count > $1.count : $0.updated > $1.updated }
    }

    func top(_ kind: Fact.Kind) -> String? { facts(kind).first?.value }

    /// Giờ Sen hay ghé (ít nhất 3 ngày khác nhau trong 7 ngày gần đây).
    var habitHours: [Int] {
        let today = Self.day(Date())
        var days: [Int: Set<Int>] = [:]
        for item in store.visits {
            let parts = item.split(separator: ":")
            guard parts.count == 2, let d = Int(parts[0]), let h = Int(parts[1]), d > today - Self.windowDays else { continue }
            days[h, default: []].insert(d)
        }
        return days.filter { $0.value.count >= Self.minDays }.keys.sorted()
    }

    var favoriteActions: [PetAction] {
        store.actions.filter { $0.value >= 2 }.sorted { $0.value > $1.value }.compactMap { PetAction(rawValue: $0.key) }.prefix(3).map { $0 }
    }

    var isEmpty: Bool {
        store.facts.isEmpty && store.actions.isEmpty && habitHours.isEmpty && store.topics.isEmpty && store.tricks.isEmpty && store.greeting == nil
    }

    /// Tóm tắt ngắn đưa cho bộ não AI chạy trên máy (không gửi lên mạng).
    var promptSummary: String {
        var parts: [String] = []
        if let name = top(.name) { parts.append("Tên Sen: \(name)") }
        let likes = facts(.like).prefix(4).map(\.value)
        if !likes.isEmpty { parts.append("Sen thích: \(likes.joined(separator: ", "))") }
        let dislikes = facts(.dislike).prefix(3).map(\.value)
        if !dislikes.isEmpty { parts.append("Sen không thích: \(dislikes.joined(separator: ", "))") }
        if let day = top(.birthday) { parts.append("Sinh nhật Sen: \(day)") }
        let notes = facts(.note).prefix(3).map(\.value)
        if !notes.isEmpty { parts.append("Sen nhờ nhớ: \(notes.joined(separator: "; "))") }
        if !habitHours.isEmpty { parts.append("Sen hay ghé lúc \(habitHours.map { "\($0) giờ" }.joined(separator: ", "))") }
        // 0.5.0: độ thân thiết và chiêu đã học, để AI trên máy nói chuyện đúng mức thân.
        parts.append("Kitty và Sen đã chơi cùng \(daysTogether) ngày, mức thân: \(bondName)")
        if !store.tricks.isEmpty { parts.append("Kitty đã được Sen dạy \(store.tricks.count) chiêu") }
        return parts.joined(separator: ". ")
    }

    func summarySentence(pet: String) -> String {
        if isEmpty { return "\(pet) mới quen Sen thôi. Sen kể cho tớ nghe về Sen đi!" }
        var parts: [String] = []
        if let name = top(.name) { parts.append("Sen tên \(name)") }
        let likes = facts(.like).prefix(3).map(\.value)
        if !likes.isEmpty { parts.append("thích \(likes.joined(separator: ", "))") }
        if let hour = habitHours.first { parts.append("hay ghé chơi lúc \(hour) giờ") }
        if let action = favoriteActions.first { parts.append("hay bảo tớ \(action.title.lowercased())") }
        return parts.isEmpty ? "\(pet) đang học dần thói quen của Sen nè." : "\(pet) nhớ: " + parts.joined(separator: ", ") + "."
    }

    // MARK: - Bộ não lớn dần mỗi ngày (0.5.0, 24/12/2026)

    /// Độ thân thiết 1–5 theo số ngày chơi cùng (không theo số câu nói).
    var bondLevel: Int {
        let days = store.daysTogether.count
        return [0, 3, 7, 14, 30].lastIndex { days >= $0 }.map { $0 + 1 } ?? 1
    }
    var daysTogether: Int { store.daysTogether.count }
    var bondName: String { ["mới quen", "quen thân", "bạn thân", "bạn rất thân", "tri kỷ"][bondLevel - 1] }
    var tricks: [Trick] { store.tricks.sorted { $0.created > $1.created } }
    var greeting: String? { store.greeting }

    /// Chủ mở app hôm nay.
    func noteDay(_ now: Date = Date()) {
        let today = Self.day(now)
        guard !store.daysTogether.contains(today) else { return }
        store.daysTogether.append(today)
        if store.daysTogether.count > 400 { store.daysTogether.removeFirst(store.daysTogether.count - 400) }
        save()
    }

    /// Chủ bảo một động tác: tập thêm. Trả về cấp mới và có vừa lên cấp không.
    func practice(_ action: PetAction, now: Date = Date()) -> (level: Int, leveledUp: Bool) {
        var skill = store.skills[action.rawValue] ?? Skill()
        let before = skill.level
        skill.count += 1
        let today = Self.day(now)
        if !skill.days.contains(today) { skill.days.append(today) }
        if skill.days.count > 60 { skill.days.removeFirst(skill.days.count - 60) }
        store.skills[action.rawValue] = skill
        save()
        return (skill.level, skill.level > before)
    }

    func skillLevel(_ action: PetAction) -> Int { store.skills[action.rawValue]?.level ?? 1 }

    /// Động tác đã tập, cấp cao trước (để hiện trong Cài đặt).
    var skillList: [(PetAction, Int)] {
        store.skills.compactMap { key, value in PetAction(rawValue: key).map { ($0, value.level) } }
            .sorted { $0.1 != $1.1 ? $0.1 > $1.1 : $0.0.title < $1.0.title }
    }

    func saveTrick(_ trick: Trick) {
        store.tricks.removeAll { $0.trigger == trick.trigger }
        store.tricks.append(trick)
        if store.tricks.count > 30 { store.tricks.removeFirst(store.tricks.count - 30) }
        save()
    }

    func saveGreeting(_ line: String) {
        store.greeting = line
        save()
    }

    func forgetTrick(_ trick: Trick) {
        store.tricks.removeAll { $0.trigger == trick.trigger }
        save()
    }

    func forgetGreeting() {
        store.greeting = nil
        save()
    }

    /// Chiêu khớp câu chủ vừa nói: trùng cả câu, hoặc câu chứa nguyên cụm (cụm từ hai chữ trở lên).
    func trick(for n: String) -> Trick? {
        store.tricks.first { t in
            n == t.trigger || (t.trigger.split(separator: " ").count >= 2 && " \(n) ".contains(" \(t.trigger) "))
        }
    }

    /// Kitty vừa làm chiêu: đếm thêm. Trả về chiêu sau khi đếm và có vừa lên cấp không.
    func useTrick(_ trick: Trick) -> (Trick, Bool) {
        guard let i = store.tricks.firstIndex(where: { $0.trigger == trick.trigger }) else { return (trick, false) }
        let before = store.tricks[i].level
        store.tricks[i].uses += 1
        save()
        return (store.tricks[i], store.tricks[i].level > before)
    }

    /// Ghi một câu vào nhật ký (qua bộ lọc riêng tư; giữ 60 câu gần nhất).
    func addDiary(fromUser: Bool, _ text: String, now: Date = Date()) {
        let clean = text.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !clean.isEmpty, Self.privateSafe(clean) else { return }
        store.diary.append(DiaryLine(day: Self.day(now), fromUser: fromUser, text: String(clean.prefix(120))))
        if store.diary.count > 60 { store.diary.removeFirst(store.diary.count - 60) }
        save()
    }

    /// Vài câu nói chuyện gần đây (hôm nay và hôm qua) cho AI chạy trên máy đọc. Không gửi lên mạng.
    func recentDialogue(limit: Int = 8, now: Date = Date()) -> String {
        let today = Self.day(now)
        return store.diary.filter { $0.day >= today - 1 }.suffix(limit)
            .map { ($0.fromUser ? "Chủ" : "Kitty") + ($0.day < today ? " (hôm qua)" : "") + ": " + $0.text }
            .joined(separator: "\n")
    }

    /// Ghi cảm xúc của chủ theo giờ ("sad", "happy").
    func noteMood(_ kind: String, now: Date = Date()) {
        let hour = Calendar.current.component(.hour, from: now)
        store.moods.append("\(Self.day(now)):\(hour):\(kind)")
        if store.moods.count > 200 { store.moods.removeFirst(store.moods.count - 200) }
        save()
    }

    /// Giờ này chủ hay buồn không (ít nhất 2 ngày khác nhau trong 14 ngày, cùng khung giờ).
    func usuallySad(at now: Date = Date()) -> Bool {
        let today = Self.day(now), hour = Calendar.current.component(.hour, from: now)
        let days = Set(store.moods.compactMap { item -> Int? in
            let p = item.split(separator: ":")
            guard p.count == 3, p[2] == "sad", Int(p[1]) == hour, let d = Int(p[0]), d > today - 14 else { return nil }
            return d
        })
        return days.count >= 2
    }

    /// Hôm qua chủ có nói câu buồn không.
    func sadYesterday(now: Date = Date()) -> Bool {
        let yesterday = Self.day(now) - 1
        return store.moods.contains { $0.hasPrefix("\(yesterday):") && $0.hasSuffix(":sad") }
    }

    private static func privateSafe(_ value: String) -> Bool {
        let n = PetBrain.normalize(value)
        let banned = ["mat khau", "password", "otp", "ma xac nhan", "so tai khoan", "stk", "so the", "cccd", "cmnd", "can cuoc", "pin"]
        if banned.contains(where: { " \(n) ".contains(" \($0) ") }) { return false }
        return value.filter(\.isNumber).count < 6
    }

    // MARK: - Xoá

    func forget(_ fact: Fact) {
        store.facts.removeAll { $0.id == fact.id }
        save()
    }

    func clearAll() {
        store = Store()
        PetAddress.clear()
        try? FileManager.default.removeItem(at: url)
    }

    // MARK: - Nội bộ

    private func remember(_ kind: Fact.Kind, _ value: String) {
        // Chỉ ghi loại và số chữ đã nhớ, không ghi nội dung (kiểm "nhớ đủ câu" trên máy ảo).
        NSLog("KittyPetBridge memory remember kind=%@ words=%ld", kind.rawValue, value.split(separator: " ").count)
        let key = "\(kind.rawValue):\(PetBrain.normalize(value))"
        if let i = store.facts.firstIndex(where: { $0.id == key }) {
            store.facts[i].count += 1
            store.facts[i].value = value
            store.facts[i].updated = Date()
        } else {
            if kind == .like { store.facts.removeAll { $0.kind == .dislike && PetBrain.normalize($0.value) == PetBrain.normalize(value) } }
            if kind == .dislike { store.facts.removeAll { $0.kind == .like && PetBrain.normalize($0.value) == PetBrain.normalize(value) } }
            store.facts.append(Fact(kind: kind, value: value, count: 1, updated: Date()))
        }
        // Giữ gọn: mỗi loại tối đa 20 điều, bỏ điều cũ ít nhắc nhất.
        for k in Fact.Kind.allCases {
            let list = facts(k)
            if list.count > 20 { let drop = Set(list.suffix(list.count - 20).map(\.id)); store.facts.removeAll { drop.contains($0.id) } }
        }
        save()
    }

    /// Bộ lọc riêng tư: không nhớ mật khẩu, mã OTP, số tài khoản/thẻ/CCCD hay chuỗi số dài.
    private static func allowed(_ value: String) -> Bool {
        let n = PetBrain.normalize(value)
        let banned = ["mat khau", "password", "otp", "ma xac nhan", "so tai khoan", "stk", "so the", "cccd", "cmnd", "can cuoc", "pin"]
        if banned.contains(where: { " \(n) ".contains(" \($0) ") }) { return false }
        let digits = value.filter(\.isNumber).count
        return digits < 6 && !n.isEmpty && value.count <= 80
    }

    /// Phần câu gốc (giữ dấu, giữ chữ hoa) sau cụm từ đã bỏ dấu.
    private static func tail(of original: String, after phrase: String, maxWords: Int) -> String? {
        let words = original.split(whereSeparator: { $0.isWhitespace }).map(String.init)
        let normalizedWords = words.map { PetBrain.normalize($0) }
        let target = phrase.split(separator: " ").map(String.init)
        guard target.count <= normalizedWords.count else { return nil }
        for start in 0...(normalizedWords.count - target.count) where Array(normalizedWords[start..<start + target.count]) == target {
            var out: [String] = []
            for word in words[(start + target.count)...] {
                let clean = word.trimmingCharacters(in: .punctuationCharacters)
                let n = PetBrain.normalize(clean)
                if ["nhe", "nha", "a", "ha", "nhi", "ne"].contains(n) && !out.isEmpty { break }
                if !clean.isEmpty { out.append(clean) }
                if word.last.map({ ".,!?;".contains($0) }) == true || out.count >= maxWords { break }
            }
            let value = out.joined(separator: " ")
            return value.isEmpty ? nil : value
        }
        return nil
    }

    private static let topicWords: [String: [String]] = [
        "ăn uống": ["an", "uong", "doi bung", "com", "pho", "banh"],
        "âm nhạc": ["nhac", "bai hat", "hat", "nhay"],
        "học tập": ["hoc", "bai tap", "thi", "kiem tra"],
        "công việc": ["lam viec", "cong ty", "hop", "deadline"],
        "cảm xúc": ["buon", "vui", "met", "co don", "nho"],
        "ngủ nghỉ": ["ngu", "buon ngu", "di ngu", "nghi"],
    ]

    private static func day(_ date: Date) -> Int {
        let start = Calendar.current.startOfDay(for: date)
        return Int((start.timeIntervalSince1970 + Double(TimeZone.current.secondsFromGMT(for: start))) / 86_400)
    }

    private func save() {
        guard let data = try? JSONEncoder().encode(store) else { return }
        let dir = url.deletingLastPathComponent()
        try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
        try? data.write(to: url, options: [.atomic, .completeFileProtection])
        var target = url
        var values = URLResourceValues()
        values.isExcludedFromBackup = true
        try? target.setResourceValues(values)
    }
}

/// Đọc được file trí nhớ của bản cũ (thiếu các mục mới): mục nào thiếu thì để trống, không mất điều đã học.
extension PetMemory.Store {
    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        self.init()
        version = try c.decodeIfPresent(Int.self, forKey: .version) ?? 1
        facts = try c.decodeIfPresent([PetMemory.Fact].self, forKey: .facts) ?? []
        visits = try c.decodeIfPresent([String].self, forKey: .visits) ?? []
        suggested = try c.decodeIfPresent([String: Int].self, forKey: .suggested) ?? [:]
        actions = try c.decodeIfPresent([String: Int].self, forKey: .actions) ?? [:]
        topics = try c.decodeIfPresent([String: Int].self, forKey: .topics) ?? [:]
        tricks = try c.decodeIfPresent([PetMemory.Trick].self, forKey: .tricks) ?? []
        greeting = try c.decodeIfPresent(String.self, forKey: .greeting)
        skills = try c.decodeIfPresent([String: PetMemory.Skill].self, forKey: .skills) ?? [:]
        daysTogether = try c.decodeIfPresent([Int].self, forKey: .daysTogether) ?? []
        diary = try c.decodeIfPresent([PetMemory.DiaryLine].self, forKey: .diary) ?? []
        moods = try c.decodeIfPresent([String].self, forKey: .moods) ?? []
    }
}
