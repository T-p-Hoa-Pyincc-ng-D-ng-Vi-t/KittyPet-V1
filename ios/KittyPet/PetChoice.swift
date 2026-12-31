import UIKit

/// Pet và skin ở Home, giống hộp Trang trí bản Android (render3d/PetModels.kt, 18/12/2026 Bước 2).
/// Mỗi Pet là thư mục pets/<tên>/ dùng chung với Android; skin là ảnh màu pets/<tên>/skins/<skin>.webp.
/// Bản iOS Demo (22/12/2026) mặc định là mèo hồng (Kitty Pink).
enum PetChoice: String, CaseIterable, Identifiable {
    case kitty = "kitty:original", pet1Original = "pet1:original"

    var id: String { rawValue }
    var petId: String { String(rawValue.split(separator: ":")[0]) }
    var skin: String { String(rawValue.split(separator: ":")[1]) }
    var title: String {
        switch self {
        case .pet1Original: return "Mèo cam"
        case .kitty: return "Mèo hồng nơ"
        }
    }
    var portrait: UIImage? {
        guard let url = Bundle.main.resourceURL?.appendingPathComponent("pets/\(petId)/portrait-original.webp") else { return nil }
        return UIImage(contentsOfFile: url.path)
    }
    var next: PetChoice {
        let all = Self.allCases
        return all[(all.firstIndex(of: self)! + 1) % all.count]
    }
}
