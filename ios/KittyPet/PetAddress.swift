import Foundation

/// Cách Kitty gọi chủ (23/12/2026, chủ dự án: "Từ đây pet sẽ nhớ tên và tuổi vận dụng vào để gọi user ko mặc định là sen";
/// "gọi là gì thì kệ user boss sen công chúa gì đấy"; "Chỉ một lần duy nhất sau cài đặt run home").
///
/// - Lần đầu vào Home sau khi cài: Kitty tự giới thiệu, hỏi cách gọi, nam hay nữ, mấy tuổi (chỉ một lần, cờ `intro_done`).
/// - Cách gọi do chủ chọn tự do (tên, Boss, Sen, Công chúa...), lưu trên máy (UserDefaults), không gửi đi đâu.
/// - Mọi câu Kitty nói viết sẵn chữ "Sen" làm chỗ trống; `apply` thay bằng cách gọi đã chọn ngay trước khi hiện và đọc.
/// - Giới tính và tuổi đưa vào lời dặn cho AI trên máy và Gemini để nói cho hợp (trẻ nhỏ thì nói đơn giản).
enum PetAddress {
    static let callKey = "user_call", genderKey = "user_gender", ageKey = "user_age", introKey = "intro_done"

    enum Gender: String, CaseIterable, Identifiable {
        case unknown = "", male = "nam", female = "nu"
        var id: String { rawValue }
        var title: String {
            switch self {
            case .unknown: return "Chưa nói"
            case .male: return "Nam"
            case .female: return "Nữ"
            }
        }
    }

    // MARK: - Đọc

    static var call: String {
        (UserDefaults.standard.string(forKey: callKey) ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
    }
    static var gender: Gender { Gender(rawValue: UserDefaults.standard.string(forKey: genderKey) ?? "") ?? .unknown }
    static var age: Int? {
        let value = UserDefaults.standard.integer(forKey: ageKey)
        return value > 0 ? value : nil
    }

    /// Cách gọi dùng trong câu nói: điều chủ chọn, chưa chọn thì "bạn".
    static var who: String { call.isEmpty ? "bạn" : call }

    static var introDone: Bool { UserDefaults.standard.bool(forKey: introKey) }

    /// Lời dặn thêm cho AI: gọi chủ thế nào, giới tính, tuổi.
    static var promptNote: String {
        var parts = ["Gọi người dùng là \"\(who)\"."]
        switch gender {
        case .male: parts.append("Người dùng là nam.")
        case .female: parts.append("Người dùng là nữ.")
        case .unknown: break
        }
        if let age {
            parts.append("Người dùng \(age) tuổi.")
            if age < 13 { parts.append("Nói thật đơn giản, dễ hiểu cho trẻ nhỏ.") }
        }
        return parts.joined(separator: " ")
    }

    // MARK: - Ghi

    static func setCall(_ value: String) {
        let clean = value.trimmingCharacters(in: .whitespacesAndNewlines.union(.punctuationCharacters))
        guard !clean.isEmpty else { return }
        UserDefaults.standard.set(String(clean.prefix(30)), forKey: callKey)
    }
    static func setGender(_ value: Gender) { UserDefaults.standard.set(value.rawValue, forKey: genderKey) }
    static func setAge(_ value: Int?) {
        if let value, (1...110).contains(value) { UserDefaults.standard.set(value, forKey: ageKey) }
        else { UserDefaults.standard.removeObject(forKey: ageKey) }
    }
    static func markIntroDone() { UserDefaults.standard.set(true, forKey: introKey) }

    /// Xoá cách gọi, giới tính, tuổi (khi chủ xoá hết điều Kitty đã học). Lời chào lần đầu không chạy lại.
    static func clear() {
        [callKey, genderKey, ageKey].forEach { UserDefaults.standard.removeObject(forKey: $0) }
    }

    // MARK: - Thay chữ "Sen" trong câu nói

    /// Thay từ "Sen" đứng riêng bằng cách gọi đã chọn; đầu câu thì viết hoa chữ đầu.
    static func apply(_ text: String, who: String = PetAddress.who) -> String {
        guard text.contains("Sen"), who != "Sen" else { return text }
        var out = ""
        var rest = Substring(text)
        while let range = rest.range(of: "Sen") {
            let before = rest[rest.startIndex..<range.lowerBound]
            let prevChar: Character? = before.last ?? out.last
            let nextChar: Character? = range.upperBound < rest.endIndex ? rest[range.upperBound] : nil
            out += before
            let standalone = !(prevChar?.isLetter ?? false) && !(nextChar?.isLetter ?? false)
            if standalone {
                let trimmed = out.trimmingCharacters(in: .whitespaces)
                let sentenceStart = trimmed.isEmpty || [".", "!", "?", "\n", ":", "\u{201C}", "\""].contains(trimmed.last.map(String.init) ?? "")
                out += sentenceStart ? capitalizedFirst(who) : who
            } else {
                out += "Sen"
            }
            rest = rest[range.upperBound...]
        }
        out += rest
        return out
    }

    private static func capitalizedFirst(_ value: String) -> String {
        guard let first = value.first else { return value }
        return first.uppercased() + value.dropFirst()
    }

    // MARK: - Đọc câu trả lời lần đầu

    struct IntroAnswer: Equatable {
        var call: String?
        var gender: Gender = .unknown
        var age: Int?
        var isEmpty: Bool { call == nil && gender == .unknown && age == nil }
    }

    /// Ví dụ: "gọi mình là Boss, nam, 25 tuổi", "tớ là công chúa nữ 8 tuổi", "dạ mình là chị Hoa, con gái, năm nay 40 tuổi".
    /// Cách gọi giữ nguyên chữ chủ nói (có dấu), tối đa 4 chữ.
    static func parseIntro(_ raw: String) -> IntroAnswer {
        var answer = IntroAnswer()
        let norm = { (w: String) in PetBrain.normalize(w) }
        var words = raw.replacingOccurrences(of: ",", with: " , ").replacingOccurrences(of: ".", with: " ")
            .split(whereSeparator: { $0 == " " || $0 == "\n" }).map(String.init)
        // Tuổi: số 1–110 đứng riêng; bỏ "tuổi", "năm nay".
        if let i = words.firstIndex(where: { w in w.allSatisfy(\.isNumber) && (Int(w).map { (1...110).contains($0) } ?? false) }) {
            answer.age = Int(words[i])
            words.remove(at: i)
        }
        words.removeAll { norm($0) == "tuoi" || ["năm", "nay"].contains($0.lowercased()) }
        // Bỏ tiếng đệm đầu câu ("dạ", "ừ") và cụm dẫn ("gọi mình là", "tên tớ là", "mình là").
        while let first = words.first, fillers.contains(norm(first)) || first == "," { words.removeFirst() }
        for lead in leads where words.count >= lead.count && words.prefix(lead.count).map(norm) == lead {
            words.removeFirst(lead.count)
            break
        }
        var kept: [String] = []
        for w in words {
            let n = norm(w)
            if n == "nu" || n == "gai" || n == "trai" {
                answer.gender = n == "trai" ? .male : .female
                if let last = kept.last, norm(last) == "con" { kept.removeLast() }
                continue
            }
            if n == "gioi" || n == "tinh" { continue }
            if w.lowercased() == "nam" {
                // "nam" sau một cách gọi là giới tính; đứng đầu hoặc sau "anh", "chị"... là tên Nam.
                let real = kept.filter { !fillers.contains(norm($0)) && $0 != "," }
                if let last = real.last, !honorifics.contains(norm(last)) { answer.gender = .male; continue }
            }
            kept.append(w)
        }
        var call: [String] = []
        for w in kept {
            if w == "," { if call.isEmpty { continue } else { break } }
            if fillers.contains(norm(w)) { continue }
            call.append(w)
        }
        if !call.isEmpty {
            answer.call = call.prefix(4).joined(separator: " ")
            if call.count == 1, call[0].lowercased() == "nam", answer.gender == .unknown { answer.gender = .male }
        }
        return answer
    }

    private static let leads: [[String]] = ["goi minh la", "goi to la", "goi toi la", "goi em la", "goi tui la", "goi la",
        "ten minh la", "ten to la", "ten toi la", "ten em la", "ten la", "minh ten la", "to ten la", "toi ten la", "em ten la",
        "minh la", "to la", "toi la", "em la", "tui la"].map { $0.split(separator: " ").map(String.init) }
    private static let fillers: Set<String> = ["nhe", "nha", "a", "va", "thi", "oi", "nho", "da", "u", "um", "vang", "ok", "con"]
    private static let honorifics: Set<String> = ["anh", "chi", "em", "be", "ban", "co", "chu", "bac", "ong", "ba", "cau", "di"]
}

/// Nhật ký (24/12/2026, "bảo mật mã nguồn"): trên iPhone thật không ghi câu chữ của người dùng (cách gọi, chiêu dạy)
/// vào nhật ký hệ thống; máy ảo CI vẫn ghi để bài thử kiểm được.
enum PetLog {
    static func user(_ text: String) -> String {
        #if targetEnvironment(simulator)
        return text
        #else
        return "[ẩn]"
        #endif
    }
}
