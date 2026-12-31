import Foundation

/// Tên clip trong pets/<tên>/model.glb: bộ 27 động tác cơ bản (chủ dự án 21/12/2026) cộng 3 clip cảm xúc của bản iOS Demo
/// (Giận, Khóc, Nhảy múa, 22/12/2026). Pet thiếu clip nào thì trang 3D phát clip gần nhất (webpet/playback.js).
enum PetClip: String, CaseIterable {
    case idle = "Idle", talk = "Talk", hello = "Hello", walk = "Walk", sit = "Sit", stand = "Stand", raiseHand = "RaiseHand"
    case laugh = "Laugh", eat = "Eat", sitIdle = "SitIdle", sleep = "Sleep", sleepDown = "SleepDown", wake = "Wake"
    case lieOnBack = "LieOnBack", lieOnBackIdle = "LieOnBackIdle", getUp = "GetUp", think = "Think", thinkChin = "ThinkChin"
    case clap = "Clap", apologize = "Apologize", thankYou = "ThankYou", ballet = "Ballet", walkBackForth = "WalkBackForth"
    case angry = "Angry", cry = "Cry", dance = "Dance"

    /// Thời lượng một lần chạy (giây), đo từ model.glb của mèo hồng.
    var seconds: Double {
        switch self {
        case .idle, .raiseHand, .think, .thankYou: return 2.4
        case .talk: return 2.0
        case .hello, .apologize: return 2.8
        case .walk: return 1.2
        case .sit, .stand: return 1.79
        case .laugh: return 2.2
        case .eat: return 3.2
        case .sitIdle, .lieOnBackIdle, .clap: return 3.0
        case .sleep, .thinkChin, .angry: return 4.0
        case .sleepDown: return 2.42
        case .wake, .lieOnBack, .getUp: return 2.5
        case .ballet: return 7.0
        case .walkBackForth: return 6.33
        case .cry: return 4.5
        case .dance: return 6.0
        }
    }

    /// Lớp hàm đi kèm: thân và hàm chạy riêng như Android (Eat, Laugh, Talk có hàm riêng; còn lại hàm nghỉ).
    var jaw: String {
        switch self {
        case .eat: return "EatJaw"
        case .laugh, .dance: return "LaughJaw"
        case .talk, .cry: return "MouthTalk"
        default: return "JawRest"
        }
    }
}

/// Hiệu ứng vẽ quanh Pet trong lúc làm động tác (chỉ là lớp SwiftUI, không đổi file 3D).
enum PetEffect: String {
    case anger, tears, notes, hearts, zzz, sparkles, food, idea
}

/// Một bước động tác: clip, lặp hay chạy một lần, giữ trong bao lâu, mặt ngủ (ảnh màu mắt nhắm) hay không.
struct PetStep {
    let clip: PetClip
    var loop: Bool = false
    var speed: Double = 1
    var hold: Double? = nil
    var sleepFace: Bool = false
    var duration: Double { hold ?? clip.seconds / speed }
}

enum PetActionGroup: String, CaseIterable, Identifiable {
    case feelings = "Cảm xúc", moves = "Vận động", care = "Chăm sóc"
    static var menu: [PetActionGroup] { allCases.filter { $0 != .feelings } }
    var id: String { rawValue }
}

/// Các động tác ở Home. Mỗi động tác là một chuỗi bước, kèm câu Pet nói, biểu tượng và hiệu ứng.
enum PetAction: String, CaseIterable, Identifiable {
    case hello, clap, laugh, dance, ballet, angry, cry, think, stretch, walk, sit, eat, lie, sleep, sorry, thanks
    /// Nhún nhẹ theo nhạc khi Sen đang nghe nhạc (tự động, không có nút).
    case groove
    /// Biểu cảm "nhận thức" (23/12/2026, chủ dự án: "tích hợp thêm một số action biểu cảm nữa để kitty có thể nhận thức"):
    /// Kitty tự làm khi thấy Sen quay lại, khen, ngạc nhiên, lắc máy, pin yếu, khuya, hay lâu không chơi. Không có nút,
    /// dùng lại clip có sẵn nên file 3D không nặng thêm.
    case excited, shy, surprised, yawn, bored, dizzy, tired
    var id: String { rawValue }

    var title: String {
        switch self {
        case .hello: return "Chào"
        case .clap: return "Vỗ tay"
        case .laugh: return "Cười"
        case .dance: return "Nhảy múa"
        case .ballet: return "Múa ba lê"
        case .groove: return "Nhún theo nhạc"
        case .angry: return "Giận dỗi"
        case .cry: return "Khóc nhè"
        case .think: return "Suy nghĩ"
        case .stretch: return "Vươn vai"
        case .walk: return "Đi dạo"
        case .sit: return "Ngồi"
        case .eat: return "Ăn"
        case .lie: return "Nằm ngửa"
        case .sleep: return "Ngủ"
        case .sorry: return "Xin lỗi"
        case .thanks: return "Cảm ơn"
        case .excited: return "Mừng rỡ"
        case .shy: return "Ngại ngùng"
        case .surprised: return "Ngạc nhiên"
        case .yawn: return "Ngáp"
        case .bored: return "Buồn chán"
        case .dizzy: return "Chóng mặt"
        case .tired: return "Mệt"
        }
    }

    var symbol: String {
        switch self {
        case .hello: return "hand.wave.fill"
        case .clap: return "hands.clap.fill"
        case .laugh: return "face.smiling.inverse"
        case .dance: return "music.note"
        case .ballet: return "figure.dance"
        case .groove: return "music.note"
        case .angry: return "flame.fill"
        case .cry: return "drop.fill"
        case .think: return "lightbulb.fill"
        case .stretch: return "figure.arms.open"
        case .walk: return "figure.walk"
        case .sit: return "chair.fill"
        case .eat: return "fork.knife"
        case .lie: return "bed.double.fill"
        case .sleep: return "moon.zzz.fill"
        case .sorry: return "hand.raised.fill"
        case .thanks: return "heart.fill"
        case .excited: return "star.fill"
        case .shy: return "face.smiling"
        case .surprised: return "exclamationmark.circle.fill"
        case .yawn: return "moon.fill"
        case .bored: return "hourglass"
        case .dizzy: return "tornado"
        case .tired: return "battery.25"
        }
    }

    var group: PetActionGroup {
        switch self {
        // Cảm xúc chạy tự động theo câu nói (AI), cách chạm và việc Sen đang làm (nghe nhạc), không có nút.
        case .laugh, .angry, .cry, .think, .sorry, .thanks, .groove, .excited, .shy, .surprised, .yawn, .bored, .dizzy, .tired: return .feelings
        case .hello, .clap, .dance, .ballet, .stretch, .walk: return .moves
        case .sit, .eat, .lie, .sleep: return .care
        }
    }

    var effect: PetEffect? {
        switch self {
        case .angry: return .anger
        case .cry: return .tears
        case .dance, .ballet, .groove: return .notes
        case .thanks, .hello: return .hearts
        case .sleep: return .zzz
        case .clap, .laugh: return .sparkles
        case .eat: return .food
        case .think: return .idea
        case .excited, .shy: return .hearts
        case .surprised, .dizzy: return .sparkles
        case .yawn, .tired: return .zzz
        default: return nil
        }
    }

    /// Câu Pet nói khi làm động tác ({pet} là tên Pet). Nhiều câu thì chọn ngẫu nhiên.
    var lines: [String] {
        switch self {
        case .hello: return ["Chào Sen! {pet} ở đây nè!", "Xin chào, Sen ơi!"]
        case .clap: return ["Hoan hô Sen! Giỏi quá!", "Vỗ tay nào, vui quá đi!"]
        case .laugh: return ["Hi hi hi, vui ghê!", "Ha ha, buồn cười quá Sen ơi!"]
        case .dance: return ["Nhạc lên nào! {pet} nhảy đây!", "Lắc lư theo nhịp nè Sen!"]
        case .ballet: return ["{pet} múa ba lê cho Sen xem nha.", "Kiễng chân, xoay một vòng nè!"]
        case .angry: return ["Hứ! {pet} giận rồi đó nha!", "Hừm, Sen không chơi với tớ, tớ giận!"]
        case .cry: return ["Huhu… {pet} buồn quá Sen ơi…", "Oa oa, Sen dỗ tớ đi mà…"]
        case .groove: return ["Nhạc hay quá, {pet} nhún theo nè!"]
        case .think: return ["Để {pet} nghĩ xem nào…", "Hmm, khó ghê ta…"]
        case .stretch: return ["Vươn vai một cái cho khỏe nè!", "Oáp, duỗi người thôi!"]
        case .walk: return ["{pet} đi dạo một vòng nha.", "Tung tăng đi dạo nè!"]
        case .sit: return ["{pet} ngồi ngoan đây.", "Ngồi xuống nghỉ một chút nha."]
        case .eat: return ["Măm măm, ngon quá!", "{pet} ăn cá đây, cảm ơn Sen!"]
        case .lie: return ["Nằm ngửa phơi bụng nè, mát ghê!", "{pet} lăn ra nằm một chút nha."]
        case .sleep: return ["{pet} buồn ngủ rồi, ngủ một lát nha.", "Oáp… chúc Sen ngủ ngon."]
        case .sorry: return ["{pet} xin lỗi Sen nhé.", "Tớ sai rồi, Sen bỏ qua nha."]
        case .thanks: return ["Cảm ơn Sen nhiều lắm!", "{pet} thương Sen nhất!"]
        case .excited: return ["Sen về rồi! {pet} nhớ Sen ghê luôn!", "A, Sen đây rồi! {pet} chờ Sen mãi!"]
        case .shy: return ["Hì… Sen khen làm {pet} ngại quá à.", "Ơ… {pet} đỏ mặt rồi nè."]
        case .surprised: return ["Ồ! Thật hả Sen?", "Wow, bất ngờ ghê!"]
        case .yawn: return ["Oáp… khuya rồi, Sen nhớ ngủ sớm nha.", "Oáp… {pet} hơi buồn ngủ rồi."]
        case .bored: return ["Sen ơi, chơi với {pet} chút đi mà…", "Buồn thiu… Sen bận hả?"]
        case .dizzy: return ["Ui ui, Sen lắc máy làm {pet} chóng mặt quá!", "Trời đất quay cuồng… nhẹ tay thôi Sen ơi!"]
        case .tired: return ["Pin còn ít rồi, {pet} mệt quá. Sen cắm sạc cho máy nha.", "{pet} đói pin rồi Sen ơi, sạc giúp tớ nha."]
        }
    }

    var steps: [PetStep] {
        switch self {
        case .hello: return [PetStep(clip: .hello)]
        case .clap: return [PetStep(clip: .clap, loop: true, speed: 1.15, hold: 4.2)]
        case .laugh: return [PetStep(clip: .laugh, speed: 1.1)]
        case .dance: return [PetStep(clip: .dance)]
        // Nhảy nhẹ: clip nhảy chạy chậm, một lần rồi về đứng.
        case .groove: return [PetStep(clip: .dance, speed: 0.7)]
        case .ballet: return [PetStep(clip: .ballet)]
        case .angry: return [PetStep(clip: .angry)]
        case .cry: return [PetStep(clip: .cry, loop: true, hold: 6.5)]
        case .think: return [PetStep(clip: .thinkChin)]
        case .stretch: return [PetStep(clip: .raiseHand)]
        case .walk: return [PetStep(clip: .walkBackForth)]
        case .sit: return [PetStep(clip: .sit), PetStep(clip: .sitIdle, loop: true, hold: 6), PetStep(clip: .stand)]
        case .eat: return [PetStep(clip: .sit), PetStep(clip: .eat, loop: true, hold: 6.4), PetStep(clip: .stand)]
        case .lie: return [PetStep(clip: .lieOnBack), PetStep(clip: .lieOnBackIdle, loop: true, hold: 5), PetStep(clip: .getUp)]
        case .sleep:
            return [PetStep(clip: .sleepDown, sleepFace: true),
                    PetStep(clip: .sleep, loop: true, speed: 0.65, hold: 8, sleepFace: true), PetStep(clip: .wake)]
        case .sorry: return [PetStep(clip: .apologize)]
        case .thanks: return [PetStep(clip: .thankYou)]
        case .excited: return [PetStep(clip: .hello, speed: 1.15), PetStep(clip: .clap, loop: true, speed: 1.2, hold: 2.6)]
        case .shy: return [PetStep(clip: .apologize, speed: 0.8)]
        case .surprised: return [PetStep(clip: .raiseHand, speed: 1.3), PetStep(clip: .thinkChin, hold: 2.0)]
        case .yawn: return [PetStep(clip: .raiseHand, speed: 0.6)]
        case .bored: return [PetStep(clip: .sit), PetStep(clip: .sitIdle, loop: true, hold: 4), PetStep(clip: .stand)]
        case .dizzy: return [PetStep(clip: .walkBackForth, speed: 1.8, hold: 2.6), PetStep(clip: .thinkChin, speed: 1.2, hold: 2.2)]
        case .tired: return [PetStep(clip: .sit), PetStep(clip: .sitIdle, loop: true, speed: 0.7, hold: 4), PetStep(clip: .stand)]
        }
    }

    var totalSeconds: Double { steps.reduce(0) { $0 + $1.duration } }

    /// Không còn nút động tác nào (chủ dự án 23/12/2026: "menu các nút vui chơi đã nói là bỏ, đây là hành vi tự động
    /// hoặc ra lệnh voice"): Kitty tự làm, hoặc Sen nói/nhắn lệnh ("Kitty nhảy đi").
    /// Động tác Pet tự làm khi rảnh (không nói, chỉ chạy khi app đang mở).
    static let idlePool: [PetAction] = [.stretch, .think, .walk, .sit, .lie, .laugh]
}
