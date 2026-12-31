import SwiftUI

/// Phòng của Pet. Ảnh phòng dùng chung với Android (drawable-nodpi).
enum RoomTheme: String, CaseIterable, Identifiable {
    // 18/12/2026: phòng mèo hồng mới (ảnh chủ dự án vẽ) đứng đầu và là phòng mặc định, như bản Android.
    // 28/12/2026 (chủ dự án: "bỏ chế độ noel và toàn bộ noel"): bỏ Phòng Noel; ai đang dùng thì về phòng mèo hồng.
    // 29/12/2026 (chủ dự án: "tạo background home Mừng tết dương lịch", duyệt Phòng Tết trong Store, chọn "Mẫu vàng"):
    // phòng mèo hồng thêm bóng 2027, dây cờ "CHÚC MỪNG NĂM MỚI"; bạn tự chọn, không tự bật theo ngày.
    case kitty = "bg_room_cat.webp", pink = "bg_room_pink.webp", lavender = "bg_room_full.png", tet = "bg_room_tet.webp"
    var id: String { rawValue }
    var title: String {
        switch self {
        case .kitty: return "Phòng mèo hồng"
        case .pink: return "Phòng hồng"
        case .lavender: return "Phòng tím"
        case .tet: return "Phòng Tết"
        }
    }
    var image: UIImage? { RoomDecor.image(rawValue) }
    /// Bộ icon menu cùng màu phòng (24/12/2026, chủ dự án: "chú ý các nút menu icon đẹp màu sắc phòng").
    var iconKey: String {
        switch self {
        case .kitty: return "kitty"
        case .pink: return "pink"
        case .lavender: return "lavender"
        case .tet: return "tet"
        }
    }
}

enum HomeSheet: String, Identifiable {
    // 22/12/2026 (chủ dự án): bỏ bảng "Tất cả động tác"; chỉ còn Store (đồ trang trí) và Cài đặt.
    case decor, settings
    var id: String { rawValue }
}

/// Bảng màu chung của bản Demo.
enum Palette {
    static let ink = Color(red: 0.24, green: 0.16, blue: 0.33)
    static let purple = Color(red: 0.46, green: 0.32, blue: 0.80)
    static let pink = Color(red: 1.0, green: 0.45, blue: 0.68)
    static let blush = Color(red: 1.0, green: 0.86, blue: 0.92)
    static let brand = LinearGradient(colors: [Color(red: 1, green: 0.56, blue: 0.76), Color(red: 0.66, green: 0.50, blue: 1)],
                                      startPoint: .topLeading, endPoint: .bottomTrailing)
}

/// Home bản iOS Demo (22/12/2026): phòng 3D phủ kín màn hình iPhone 16 Pro, Pet 3D, đồ trang trí, hiệu ứng cảm xúc,
/// lời nói chuyện và ô nhắn chữ / Mic. Bản này chỉ có Home và Outhome (23/12/2026), không máy chủ riêng.
/// 22/12/2026 (chủ dự án: "các menu chạy nhảy cười xóa, chỉ có icon Store chứa các decor thôi, bung rộng màn home ra"):
/// không còn hàng nút động tác; động tác gọi bằng chạm, bằng lời ("Kitty nhảy đi") hoặc Pet tự chơi.
/// Store, Outhome và Cài đặt nổi trên phòng, icon đầu mèo Kitty 3D (23/12/2026, chủ dự án: "đổi menu icon khác,
/// tạo icon biểu tượng kitty nổi 3D màu tương đồng dễ thấy").
struct HomeView: View {
    @StateObject private var pet = PetController()
    /// Outhome bắt buộc (22/12/2026): Kitty nổi ra ngoài app bằng cửa sổ Picture in Picture (PetOuthome.swift).
    @StateObject private var outhome = PetOuthome()
    @Environment(\.scenePhase) private var phase
    @AppStorage("home_room_theme_v2") private var roomName = RoomTheme.kitty.rawValue
    @AppStorage("home_pet_demo") private var petKey = PetChoice.kitty.rawValue
    @AppStorage("room_decor") private var decorRaw = ""  // 28/12/2026: mở app lần đầu phòng trống, không đồ trang trí
    @AppStorage("graphics_hq") private var highQuality = true
    @AppStorage("room_light_auto") private var lightAuto = true
    @State private var sheet: HomeSheet?
    @State private var reloadToken = 0

    /// Tỉ lệ ảnh phòng 9:16; ảnh phòng và Pet 3D dùng chung một khung để mèo đứng đúng trên thảm (88% chiều cao ảnh).
    static let roomAspect: CGFloat = 0.5625

    private var room: RoomTheme { RoomTheme(rawValue: roomName) ?? .kitty }
    private var choice: PetChoice { PetChoice(rawValue: petKey) ?? .kitty }
    private var decor: Set<RoomDecor> { RoomDecor.decode(decorRaw) }

    var body: some View {
        ZStack {
            Palette.blush.ignoresSafeArea()
            roomStage
            // Lớp video của cửa sổ nổi Outhome phải nằm trong cảnh; khung rất nhỏ, gần như trong suốt, không nhận chạm.
            OuthomeHost(view: outhome.host).frame(width: 4, height: 4).opacity(0.02).allowsHitTesting(false)
            VStack(spacing: 10) {
                HomeHeader(pet: pet, voice: pet.voice, outhome: outhome, room: room, sheet: $sheet)
                TalkCorner(lines: pet.talk, voice: pet.voice)
                Spacer(minLength: 0)
                statusCard
                ChatBar(pet: pet, voice: pet.voice)
            }
            .padding(.horizontal, 14)
            .padding(.top, 4)
            .padding(.bottom, 8)
            if pet.askMic { MicExplain(pet: pet).transition(.opacity) }
            if pet.dimmed {
                Color.black.ignoresSafeArea()
                    .overlay(Text("\(pet.name) đang ngủ. Chạm để đánh thức.").font(.footnote).foregroundColor(.white.opacity(0.25)))
                    .onTapGesture { pet.tapped() }
                    .transition(.opacity)
            }
        }
        .sheet(item: $sheet) { which in
            switch which {
            case .decor: DecorSheet(pet: pet, roomName: $roomName, petKey: $petKey, decorRaw: $decorRaw, lightAuto: $lightAuto)
                .presentationDetents([.medium, .large])
            case .settings: SettingsSheet(pet: pet, highQuality: $highQuality).presentationDetents([.large])
            }
        }
        .onChange(of: phase) { value in pet.setActive(value == .active) }
        .onChange(of: petKey) { _ in pet.ready = false }
        .onChange(of: highQuality) { _ in pet.ready = false }
        .onAppear(perform: applyDemoArguments)
        .preferredColorScheme(.light)
    }

    // MARK: Phòng

    private var roomStage: some View {
        GeometryReader { full in
            let width = max(full.size.width, full.size.height * Self.roomAspect)
            let height = width / Self.roomAspect
            ZStack {
                if let art = room.image {
                    Image(uiImage: art).resizable().aspectRatio(Self.roomAspect, contentMode: .fit)
                } else {
                    Palette.blush
                }
                if lightAuto {
                    let tint = RoomLight.tint()
                    tint.0.opacity(tint.1).blendMode(.multiply).allowsHitTesting(false)
                }
                RoomDecorLayer(shown: decor, active: pet.active)
                // Đổi Pet hoặc mức đồ họa thì nạp lại trang 3D; đổi skin chỉ thay ảnh màu (không nạp lại).
                PetWebView(controller: pet, petId: choice.petId, highQuality: highQuality)
                    .id("\(choice.petId)-\(highQuality)-\(reloadToken)")
                PetEffectLayer(effect: pet.effect, active: pet.active, started: pet.effectStarted)
                // Mép trên và dưới hơi tối cho chữ dễ đọc trên mọi phòng.
                VStack {
                    LinearGradient(colors: [.black.opacity(0.18), .clear], startPoint: .top, endPoint: .bottom).frame(height: height * 0.16)
                    Spacer()
                    LinearGradient(colors: [.clear, .black.opacity(0.16)], startPoint: .top, endPoint: .bottom).frame(height: height * 0.2)
                }
                .allowsHitTesting(false)
            }
            .frame(width: width, height: height)
            .position(x: full.size.width / 2, y: full.size.height - height / 2)
        }
        .ignoresSafeArea()
    }

    @ViewBuilder private var statusCard: some View {
        if let failure = pet.failure {
            VStack(spacing: 10) {
                Label(failure, systemImage: "exclamationmark.triangle.fill").font(.footnote).foregroundColor(Palette.ink)
                Button {
                    pet.failure = nil
                    reloadToken += 1
                } label: {
                    Text("Thử lại").font(.subheadline.bold()).padding(.horizontal, 22).padding(.vertical, 9)
                        .background(Palette.brand).foregroundColor(.white).clipShape(Capsule())
                }
            }
            .padding(14).background(.regularMaterial).clipShape(RoundedRectangle(cornerRadius: 20, style: .continuous))
        } else if !pet.ready {
            HStack(spacing: 10) {
                ProgressView().tint(Palette.purple)
                Text("Đang gọi \(pet.name)…").font(.subheadline.weight(.semibold)).foregroundColor(Palette.ink)
            }
            .padding(.horizontal, 18).padding(.vertical, 11).background(.ultraThinMaterial).clipShape(Capsule())
        }
    }

    private func applyDemoArguments() {
        // 28/12/2026: dọn dữ liệu cũ có Noel (phòng Noel, cây thông, mũ Noel) để Store không chọn món đã bỏ.
        // Máy ảo CI: -demoOldNoel giả dữ liệu cũ của bản 0.5.6 trước khi dọn.
        if CommandLine.arguments.contains("-demoOldNoel") {
            roomName = "bg_room_noel.webp"; decorRaw = "garland,gifts,tree"
            UserDefaults.standard.set("santa,glasses", forKey: PetWear.storageKey)
        }
        let oldRoom = roomName, oldDecor = decorRaw, oldWear = UserDefaults.standard.string(forKey: PetWear.storageKey) ?? ""
        if RoomTheme(rawValue: roomName) == nil { roomName = RoomTheme.kitty.rawValue }
        decorRaw = RoomDecor.encode(RoomDecor.decode(decorRaw))
        UserDefaults.standard.set(PetWear.encode(PetWear.decode(oldWear)), forKey: PetWear.storageKey)
        if oldRoom != roomName || oldDecor != decorRaw || oldWear != PetWear.encode(PetWear.decode(oldWear)) {
            NSLog("KittyPetBridge home migrate room=%@ decor=%@ wear=%@", roomName, decorRaw.isEmpty ? "none" : decorRaw, PetWear.encode(PetWear.decode(oldWear)))
        }
        let args = CommandLine.arguments
        if args.contains("-demoDecor") {
            decorRaw = RoomDecor.encode(Set(RoomDecor.allCases))
        }
        // Máy ảo CI: chụp nút menu theo màu từng phòng (-demoRoom kitty|pink|lavender|tet).
        if let raw = PetController.argument(after: "-demoRoom"), let theme = RoomTheme.allCases.first(where: { $0.iconKey == raw }) {
            roomName = theme.rawValue
            NSLog("KittyPetBridge home room=%@ demo=%@", theme.rawValue, raw)
        }
        if let raw = PetController.argument(after: "-demoWear") {
            UserDefaults.standard.set(PetWear.encode(PetWear.decode(raw)), forKey: PetWear.storageKey)
        }
        if args.contains("-demoOuthome") {
            Task { @MainActor in
                try? await Task.sleep(nanoseconds: 8_000_000_000)
                await outhome.toggle(pet: pet)
            }
        }
        if let raw = PetController.argument(after: "-demoSheet"), let which = HomeSheet(rawValue: raw) {
            Task { @MainActor in
                try? await Task.sleep(nanoseconds: 6_000_000_000)
                sheet = which
            }
        }
    }
}

// MARK: - Thanh trên (chữ nổi trên phòng, Store và Cài đặt nổi góc phải)

private struct HomeHeader: View {
    @ObservedObject var pet: PetController
    @ObservedObject var voice: PetVoice
    @ObservedObject var outhome: PetOuthome
    let room: RoomTheme
    @Binding var sheet: HomeSheet?

    private var status: String {
        if voice.listening { return PetAddress.apply("Đang nghe Sen nói…") }
        if pet.thinking { return "Đang nghĩ câu trả lời…" }
        if outhome.phase == .preparing { return "Đang chuẩn bị ra ngoài…" }
        if outhome.phase == .on { return "Đang ở ngoài, nổi trên màn hình" }
        if pet.sleeping { return "Đang ngủ, chạm để đánh thức" }
        if let action = pet.currentAction { return action.title }
        if voice.speaking { return "Đang nói chuyện" }
        return PetAddress.apply("Đang chơi với Sen")
    }

    var body: some View {
        HStack(alignment: .top, spacing: 10) {
            // Không khung kính: tên và trạng thái nổi thẳng trên phòng, viền sáng mờ để đọc được trên mọi màu phòng.
            VStack(alignment: .leading, spacing: 2) {
                HStack(spacing: 6) {
                    Text(pet.name).font(.system(.title3, design: .rounded).weight(.heavy)).foregroundColor(Palette.purple)
                    Text("DEMO").font(.system(size: 9, weight: .black, design: .rounded)).foregroundColor(.white)
                        .padding(.horizontal, 5).padding(.vertical, 2).background(Palette.pink).clipShape(Capsule())
                }
                Text(status).font(.caption.weight(.semibold)).foregroundColor(Palette.ink.opacity(0.8)).lineLimit(1)
                if let end = pet.timerEnd {
                    Button { pet.cancelTimer() } label: {
                        Label { Text(timerInterval: Date()...max(end, Date()), countsDown: true).monospacedDigit() }
                            icon: { Image(systemName: "timer") }
                            .font(.caption.bold()).padding(.horizontal, 8).padding(.vertical, 5)
                            .background(.ultraThinMaterial).clipShape(Capsule())
                    }
                    .foregroundColor(Palette.ink)
                    .padding(.top, 4)
                }
            }
            .shadow(color: .white.opacity(0.9), radius: 4)
            Spacer(minLength: 4)
            VStack(spacing: 10) {
                KittyIcon(file: "kitty_store_\(room.iconKey).png", fallback: "bag.fill", label: "Store") { sheet = .decor }
                // Outhome bắt buộc; Cài đặt gắn ngay dưới Outhome trong cùng một khung trắng mờ (giống bản Android).
                VStack(spacing: 6) {
                    ZStack {
                        KittyIcon(file: "kitty_outhome_\(room.iconKey).png", fallback: "rectangle.portrait.and.arrow.right",
                                  label: outhome.phase == .on ? "Kitty đang ở ngoài, chạm để gọi về" : "Outhome, đưa Kitty ra ngoài",
                                  active: outhome.phase == .on) {
                            Task { await outhome.toggle(pet: pet) }
                        }
                        if outhome.phase == .preparing { ProgressView().tint(.white) }
                    }
                    KittyIcon(file: "kitty_settings_\(room.iconKey).png", fallback: "gearshape.fill", label: "Cài đặt", size: 44) { sheet = .settings }
                }
                .padding(.vertical, 4).padding(.horizontal, 2)
                .background(Color.white.opacity(0.35))
                .clipShape(Capsule())
                // Xoay 360° bật trong Cài đặt; đang xoay thì có nút này để tắt nhanh.
                if pet.inspect {
                    RoundIcon(symbol: "rotate.3d", selected: true) { pet.toggleInspect() }
                        .accessibilityLabel("Tắt xoay 360°")
                }
            }
        }
        .padding(.horizontal, 4).padding(.top, 2)
    }
}

/// Nút đầu mèo Kitty 3D (ảnh trong ios/KittyPet/Icons, nền trong suốt, có bóng và viền sẵn).
/// `active`: Outhome đang bật thì thêm chấm xanh ở góc dưới.
private struct KittyIcon: View {
    let file: String
    let fallback: String
    let label: String
    var size: CGFloat = 56
    var active = false
    let action: () -> Void
    var body: some View {
        Button(action: action) {
            Group {
                if let art = RoomDecor.image(file) {
                    Image(uiImage: art).resizable().scaledToFit()
                } else {
                    Image(systemName: fallback).font(.system(size: 20, weight: .bold)).foregroundColor(.white)
                        .frame(maxWidth: .infinity, maxHeight: .infinity).background(Palette.brand).clipShape(Circle())
                }
            }
            .frame(width: size, height: size)
            .overlay(alignment: .bottomTrailing) {
                if active {
                    Circle().fill(Color(red: 0.24, green: 0.75, blue: 0.48))
                        .overlay(Circle().stroke(Color.white, lineWidth: 2))
                        .frame(width: size * 0.28, height: size * 0.28)
                }
            }
        }
        .buttonStyle(.plain)
        .accessibilityLabel(label)
    }
}

private struct RoundIcon: View {
    let symbol: String
    var selected = false
    let action: () -> Void
    var body: some View {
        Button(action: action) {
            Image(systemName: symbol).font(.system(size: 15, weight: .semibold))
                .frame(width: 36, height: 36)
                .foregroundColor(selected ? .white : Palette.ink)
                .background(selected ? AnyShapeStyle(Palette.brand) : AnyShapeStyle(Color.white.opacity(0.7)))
                .clipShape(Circle())
        }
    }
}

// MARK: - Lời nói chuyện (một dòng trước, một dòng đang nói)

/// Chữ thoại góc trái (24/12/2026, chủ dự án: "text thoại hiển thị góc trái màn hình, chữ không nền,
/// tự động xóa câu thoại sau 2 giây chạy"). Không có khung nền; viền sáng mờ quanh chữ để đọc được trên mọi phòng.
/// Câu đang nghe hiện ở đây luôn. Mỗi câu tự xóa 2 giây sau khi Kitty nói xong (PetController.expire).
private struct TalkCorner: View {
    let lines: [TalkLine]
    @ObservedObject var voice: PetVoice

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            ForEach(lines) { line in
                say(line.text, fromUser: line.fromUser)
                    .transition(.opacity)
            }
            if voice.listening, !voice.heard.isEmpty {
                say(voice.heard, fromUser: true).opacity(0.8)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.trailing, 90)  // chừa chỗ cho Pet, chữ không đè lên mặt Kitty
        .animation(.easeOut(duration: 0.35), value: lines)
        .allowsHitTesting(false)
    }

    private func say(_ text: String, fromUser: Bool) -> some View {
        Text(text)
            .font(.system(fromUser ? .footnote : .subheadline, design: .rounded).weight(fromUser ? .semibold : .bold))
            .foregroundColor(fromUser ? Palette.pink : Palette.ink)
            .multilineTextAlignment(.leading)
            .lineLimit(4)
            .shadow(color: .white.opacity(0.95), radius: 1.5)
            .shadow(color: .white.opacity(0.7), radius: 4)
    }
}

/// Giải thích trước khi iPhone hỏi quyền Mic (hợp đồng âm thanh 25/10/2026: nói rõ vì sao rồi mới xin quyền).
private struct MicExplain: View {
    @ObservedObject var pet: PetController

    var body: some View {
        ZStack {
            Color.black.opacity(0.25).ignoresSafeArea().onTapGesture { pet.answerMic(allow: false) }
            VStack(spacing: 14) {
                Image(systemName: "mic.circle.fill").font(.system(size: 46)).foregroundStyle(Palette.brand)
                Text("\(pet.name) muốn nghe bạn nói").font(.system(.headline, design: .rounded))
                Text("Mic chỉ bật khi bạn bấm nút Mic hoặc khi \(pet.name) hỏi bạn, im 5 giây là tắt. Không nghe ngầm, không ghi âm lại. Lời nói được đổi thành chữ ngay trên iPhone khi máy hỗ trợ.")
                    .font(.footnote).foregroundColor(.secondary).multilineTextAlignment(.center)
                Button { pet.answerMic(allow: true) } label: {
                    Text("Cho phép và bắt đầu nói").font(.subheadline.weight(.bold)).foregroundColor(.white)
                        .frame(maxWidth: .infinity).frame(height: 46).background(Palette.brand).clipShape(Capsule())
                }
                Button("Để sau") { pet.answerMic(allow: false) }
                    .font(.subheadline.weight(.semibold)).foregroundColor(Palette.ink)
            }
            .padding(22)
            .background(.regularMaterial)
            .clipShape(RoundedRectangle(cornerRadius: 26, style: .continuous))
            .padding(.horizontal, 28)
        }
    }
}

// MARK: - Ô nhắn chữ và Mic

/// 24/12/2026 (chủ dự án: "Khung chat chỉ hiển thị khi user tắt Voice"): bật "Pet nói thành tiếng" thì chỉ có nút Mic;
/// tắt thì hiện ô nhắn chữ.
private struct ChatBar: View {
    @ObservedObject var pet: PetController
    @ObservedObject var voice: PetVoice
    @AppStorage("voice_on") private var voiceOn = true
    @State private var draft = ""
    @FocusState private var typing: Bool

    var body: some View {
        VStack(spacing: 6) {
            if voice.listening, voice.heard.isEmpty {
                // Câu đang nghe hiện ở góc trái; ở đây chỉ báo Mic đang bật.
                Text("Tớ đang nghe nè… (im 5 giây là tắt Mic)")
                    .font(.footnote.weight(.semibold)).foregroundColor(Palette.ink).lineLimit(1)
                    .padding(.horizontal, 12).padding(.vertical, 7).background(.regularMaterial).clipShape(Capsule())
            }
            HStack(spacing: 8) {
                if voiceOn { Spacer(minLength: 0) } else {
                HStack {
                    TextField("Nói với \(pet.name)… (vd: Kitty nhảy đi)", text: $draft)
                        .focused($typing)
                        .submitLabel(.send)
                        .onSubmit(send)
                        .font(.system(.subheadline, design: .rounded))
                    if !draft.isEmpty {
                        Button(action: send) {
                            Image(systemName: "arrow.up.circle.fill").font(.system(size: 26)).foregroundStyle(Palette.brand)
                        }
                    }
                }
                .padding(.leading, 16).padding(.trailing, 6).frame(height: 48)
                .background(.regularMaterial).clipShape(Capsule())
                }
                Button { typing = false; pet.listen() } label: {
                    ZStack {
                        Circle().fill(voice.listening ? AnyShapeStyle(Color.red) : AnyShapeStyle(Palette.brand))
                        Image(systemName: voice.listening ? "stop.fill" : "mic.fill").font(.system(size: 19, weight: .bold)).foregroundColor(.white)
                    }
                    .frame(width: 48, height: 48)
                    .shadow(color: (voice.listening ? Color.red : Palette.pink).opacity(0.45), radius: voice.listening ? 12 : 6)
                    .scaleEffect(voice.listening ? 1.08 : 1)
                    .animation(voice.listening ? .easeInOut(duration: 0.6).repeatForever(autoreverses: true) : .default, value: voice.listening)
                }
                .disabled(!pet.ready)
            }
        }
    }

    private func send() {
        let text = draft
        draft = ""
        Task { await pet.send(text) }
    }
}
