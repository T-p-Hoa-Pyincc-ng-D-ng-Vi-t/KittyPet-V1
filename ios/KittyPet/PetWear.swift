import SwiftUI

/// Đồ làm đẹp 3D cho mèo. Mỗi món là mesh nằm sẵn trong model.glb của Pet, gắn vào xương
/// đầu/cổ/chân nên đi theo mọi động tác. Miễn phí. Đồ đeo mặc định không đeo, người dùng tự chọn trong Store.
/// 28/12/2026 (chủ dự án: "bỏ chế độ noel và toàn bộ noel thiết kế store các vật phẩm nâng cao ưu tiên làm đẹp cho pet"):
/// bỏ mũ Noel (và vương miện đã bỏ từ 24/12) khỏi GLB. Mỗi chỗ (đầu, mắt, chân) chỉ đeo một món; mỗi món chọn được màu hồng,
/// tím, trắng, vàng. 28/12/2026 (chủ dự án: "quá xấu", chọn "Gỡ đồ mới, giữ bỏ Noel"): gỡ 7 món ghép bằng khối (nơ, vòng hoa,
/// kẹp ngôi sao, kính tim, vòng cổ chuông, ngọc trai, nơ cổ), còn nón sinh nhật, kính râm, giày bông cho tới khi có mẫu đẹp.
enum PetWearSlot: String, CaseIterable, Identifiable {
    case head, eyes, feet
    var id: String { rawValue }
    var title: String {
        switch self {
        case .head: return "Trên đầu"
        case .eyes: return "Mắt"
        case .feet: return "Chân"
        }
    }
}

/// Bảng màu trùng add_wearables.py (COLORS) và webpet/pet.js (WEAR_COLORS).
enum PetWearColor: String, CaseIterable, Identifiable {
    case pink, purple, white, gold
    var id: String { rawValue }
    var title: String {
        switch self {
        case .pink: return "hồng"
        case .purple: return "tím"
        case .white: return "trắng"
        case .gold: return "vàng"
        }
    }
    var swatch: Color {
        switch self {
        case .pink: return Color(red: 1.0, green: 0.42, blue: 0.66)
        case .purple: return Color(red: 0.62, green: 0.45, blue: 1.0)
        case .white: return Color(red: 0.97, green: 0.96, blue: 0.95)
        case .gold: return Color(red: 1.0, green: 0.78, blue: 0.28)
        }
    }
}

enum PetWear: String, CaseIterable, Identifiable {
    case party, glasses, shoes
    var id: String { rawValue }

    var title: String {
        switch self {
        case .party: return "Nón sinh nhật"
        case .glasses: return "Kính râm"
        case .shoes: return "Giày bông"
        }
    }

    var symbol: String {
        switch self {
        case .party: return "party.popper.fill"
        case .glasses: return "sunglasses.fill"
        case .shoes: return "shoeprints.fill"
        }
    }

    var slot: PetWearSlot {
        switch self {
        case .party: return .head
        case .glasses: return .eyes
        case .shoes: return .feet
        }
    }

    /// Màu mặc định khi chưa chọn (trùng màu gốc trong GLB).
    var defaultColor: PetWearColor { self == .party ? .purple : .pink }

    /// Động từ cho câu nói của Kitty.
    var verb: String {
        switch slot {
        case .head: return "đội"
        case .eyes: return "đeo"
        case .feet: return "mang"
        }
    }

    static let storageKey = "pet_wear"

    /// Lưu dạng "party.pink,glasses.gold". Món đã bỏ (santa, crown) bị bỏ qua; món cũ không màu ("party") lấy màu mặc định.
    static func decode(_ raw: String) -> [PetWear: PetWearColor] {
        var out: [PetWear: PetWearColor] = [:]
        for token in raw.split(separator: ",") {
            let parts = token.split(separator: ".", maxSplits: 1).map(String.init)
            guard let item = PetWear(rawValue: parts[0]) else { continue }
            let color = parts.count > 1 ? (PetWearColor(rawValue: parts[1]) ?? item.defaultColor) : item.defaultColor
            out = out.filter { $0.key.slot != item.slot }  // dữ liệu cũ có hai món cùng chỗ: giữ món sau
            out[item] = color
        }
        return out
    }

    static func encode(_ worn: [PetWear: PetWearColor]) -> String {
        allCases.compactMap { item in worn[item].map { "\(item.rawValue).\($0.rawValue)" } }.joined(separator: ",")
    }

    /// Đeo (cất món cùng chỗ) hoặc cởi một món. color nil = giữ màu đang chọn hoặc màu mặc định.
    static func set(_ item: PetWear, on: Bool, color: PetWearColor? = nil, in raw: String) -> String {
        var worn = decode(raw)
        if on {
            let keep = color ?? worn[item] ?? item.defaultColor
            worn = worn.filter { $0.key.slot != item.slot }
            worn[item] = keep
        } else {
            worn[item] = nil
        }
        return encode(worn)
    }

    static func toggle(_ item: PetWear, in raw: String) -> String {
        set(item, on: decode(raw)[item] == nil, in: raw)
    }

    /// Gửi sang trang 3D (pet.js): ["party.pink", ...].
    static var stored: [String] {
        let raw = encode(decode(UserDefaults.standard.string(forKey: storageKey) ?? ""))
        return raw.isEmpty ? [] : raw.split(separator: ",").map(String.init).sorted()
    }
}
