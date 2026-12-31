import AVFoundation
import SwiftUI

// MARK: - Store: đồ cho mèo và trang trí (miễn phí)

struct DecorSheet: View {
    @ObservedObject var pet: PetController
    @Binding var roomName: String
    @Binding var petKey: String
    @Binding var decorRaw: String
    @Binding var lightAuto: Bool
    @AppStorage(PetWear.storageKey) private var wearRaw = ""
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 18) {
                    // 28/12/2026 (chủ dự án: "thiết kế store các vật phẩm nâng cao ưu tiên làm đẹp cho pet"): mục Làm đẹp đứng đầu Store,
                    // chia theo chỗ đeo (mỗi chỗ một món), mỗi món có nút Dùng/Cởi và 4 màu. Nói "Kitty đeo kính râm màu vàng", "Kitty cởi kính" cũng được.
                    let worn = PetWear.decode(wearRaw)
                    HStack {
                        section("Làm đẹp cho Kitty")
                        Spacer()
                        if !worn.isEmpty {
                            Button("Cởi hết") { wearRaw = ""; pet.refreshWear() }
                                .font(.footnote.weight(.bold)).foregroundColor(Palette.pink)
                                .accessibilityLabel("Cởi hết đồ làm đẹp")
                        }
                    }
                    ForEach(PetWearSlot.allCases) { slot in
                        Text(slot.title).font(.subheadline.weight(.heavy)).foregroundColor(Palette.purple)
                        LazyVGrid(columns: [GridItem(.adaptive(minimum: 150), spacing: 10)], spacing: 10) {
                            ForEach(PetWear.allCases.filter { $0.slot == slot }) { item in
                                WearCard(item: item, color: worn[item]) { on, color in
                                    wearRaw = PetWear.set(item, on: on, color: color, in: wearRaw)
                                    NSLog("KittyPetBridge wear store item=%@ on=%@ color=%@", item.rawValue, on ? "yes" : "no", (color ?? item.defaultColor).rawValue)
                                    pet.refreshWear()
                                }
                            }
                        }
                    }
                    Text("Miễn phí. Mỗi chỗ đeo một món, đồ đi theo mọi động tác. Chạm chấm màu để đổi màu. Nói \"Kitty đội nón sinh nhật màu hồng\" hay \"Kitty cởi kính\" cũng được.")
                        .font(.footnote).foregroundColor(.secondary)
                    section("Phòng")
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 12) {
                            ForEach(RoomTheme.allCases) { room in
                                Button { roomName = room.rawValue } label: {
                                    VStack(spacing: 6) {
                                        Group {
                                            if let art = room.image { Image(uiImage: art).resizable().scaledToFill() } else { Palette.blush }
                                        }
                                        .frame(width: 86, height: 130).clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                                        .overlay(RoundedRectangle(cornerRadius: 14, style: .continuous)
                                            .stroke(roomName == room.rawValue ? Palette.pink : .clear, lineWidth: 3))
                                        Text(room.title).font(.caption.weight(.bold)).foregroundColor(Palette.ink)
                                    }
                                }
                            }
                        }
                    }
                    section("Pet")
                    HStack(spacing: 12) {
                        ForEach(PetChoice.allCases) { choice in
                            Button {
                                if petKey != choice.rawValue { petKey = choice.rawValue }
                            } label: {
                                HStack(spacing: 10) {
                                    Group {
                                        if let img = choice.portrait { Image(uiImage: img).resizable().scaledToFill() } else { Palette.blush }
                                    }
                                    .frame(width: 48, height: 48).clipShape(Circle())
                                    Text(choice.title).font(.subheadline.weight(.bold)).foregroundColor(Palette.ink)
                                    Spacer(minLength: 0)
                                }
                                .padding(10).frame(maxWidth: .infinity)
                                .background(Color.white.opacity(0.8))
                                .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
                                .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous)
                                    .stroke(petKey == choice.rawValue ? Palette.pink : .clear, lineWidth: 3))
                            }
                        }
                    }
                    section("Đồ trang trí")
                    LazyVGrid(columns: [GridItem(.adaptive(minimum: 150), spacing: 10)], spacing: 10) {
                        ForEach(RoomDecor.allCases) { item in
                            let on = RoomDecor.decode(decorRaw).contains(item)
                            Button {
                                var set = RoomDecor.decode(decorRaw)
                                if on { set.remove(item) } else { set.insert(item) }
                                decorRaw = RoomDecor.encode(set)
                            } label: {
                                HStack(spacing: 8) {
                                    Image(systemName: item.symbol).font(.system(size: 16, weight: .bold))
                                        .frame(width: 32, height: 32)
                                        .background(on ? AnyShapeStyle(Palette.brand) : AnyShapeStyle(Color.gray.opacity(0.18)))
                                        .foregroundColor(on ? .white : Palette.ink).clipShape(Circle())
                                    Text(item.title).font(.footnote.weight(.bold)).foregroundColor(Palette.ink).multilineTextAlignment(.leading)
                                    Spacer(minLength: 0)
                                    Image(systemName: on ? "checkmark.circle.fill" : "circle").foregroundColor(on ? Palette.pink : .gray)
                                }
                                .padding(10).background(Color.white.opacity(0.8))
                                .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                            }
                        }
                    }
                    Toggle(isOn: $lightAuto) {
                        Label("Ánh sáng phòng theo giờ (sáng, chiều, tối)", systemImage: "sun.haze.fill").font(.subheadline.weight(.semibold))
                    }
                    .tint(Palette.pink)
                    Text("Mọi đồ trang trí đều miễn phí, chạy trên máy.").font(.footnote).foregroundColor(.secondary)
                }
                .padding(16)
            }
            .background(Palette.blush.opacity(0.5))
            .navigationTitle("Store")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar { ToolbarItem(placement: .confirmationAction) { Button("Xong") { dismiss() } } }
        }
    }

    private func section(_ title: String) -> some View {
        Text(title).font(.system(.headline, design: .rounded).weight(.heavy)).foregroundColor(Palette.ink)
    }
}

// MARK: - Cài đặt

/// Thẻ một món làm đẹp: biểu tượng, tên, 4 chấm màu (chạm là đeo màu đó), nút Dùng/Cởi.
private struct WearCard: View {
    let item: PetWear
    let color: PetWearColor?  // nil = chưa đeo
    let change: (Bool, PetWearColor?) -> Void

    var body: some View {
        let on = color != nil
        VStack(spacing: 8) {
            HStack(spacing: 10) {
                Image(systemName: item.symbol).font(.system(size: 22, weight: .bold))
                    .frame(width: 46, height: 46)
                    .background(on ? AnyShapeStyle((color ?? item.defaultColor).swatch) : AnyShapeStyle(Color.white))
                    .foregroundColor(on ? (color == .white ? Palette.purple : .white) : Palette.purple).clipShape(Circle())
                    .shadow(color: Palette.pink.opacity(on ? 0.45 : 0.15), radius: on ? 8 : 3)
                Text(item.title).font(.footnote.weight(.bold)).foregroundColor(Palette.ink).lineLimit(2).minimumScaleFactor(0.85)
                Spacer(minLength: 0)
            }
            HStack(spacing: 8) {
                ForEach(PetWearColor.allCases) { c in
                    Button { change(true, c) } label: {
                        Circle().fill(c.swatch).frame(width: 24, height: 24)
                            .overlay(Circle().stroke(Color.black.opacity(0.12), lineWidth: 1))
                            .overlay(Circle().stroke(Palette.ink, lineWidth: color == c ? 2.5 : 0).padding(-3))
                    }
                    .accessibilityLabel("\(item.title) màu \(c.title)")
                }
                Spacer(minLength: 0)
            }
            Button { change(!on, nil) } label: {
                Text(on ? "Cởi" : "Dùng").font(.caption.weight(.heavy))
                    .frame(maxWidth: .infinity).padding(.vertical, 6)
                    .background(on ? AnyShapeStyle(Color.gray.opacity(0.18)) : AnyShapeStyle(Palette.brand))
                    .foregroundColor(on ? Palette.ink : .white).clipShape(Capsule())
            }
            .accessibilityLabel(on ? "Cởi \(item.title)" : "Dùng \(item.title)")
        }
        .padding(10).frame(maxWidth: .infinity)
        .background(Color.white.opacity(0.85))
        .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
        .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous).stroke(on ? Palette.pink : .clear, lineWidth: 2.5))
    }
}

struct SettingsSheet: View {
    @ObservedObject var pet: PetController
    @Binding var highQuality: Bool
    @Environment(\.dismiss) private var dismiss
    @AppStorage("pet_name") private var petName = ""
    @AppStorage("voice_on") private var voiceOn = true
    @AppStorage("voice_rate") private var rate = 0.5
    @AppStorage("voice_pitch") private var pitch = 1.22
    @AppStorage("voice_id") private var voiceId = ""
    @AppStorage("auto_play") private var autoPlay = true
    @AppStorage(PetCloudAI.enabledKey) private var cloudOn = true
    // 23/12/2026: cách Kitty gọi chủ, giới tính, tuổi (chủ dự án: "pet.cũn vẫn đổi.tên trong settjng").
    @AppStorage(PetAddress.callKey) private var callName = ""
    @AppStorage(PetAddress.genderKey) private var genderRaw = ""
    @AppStorage(PetAddress.ageKey) private var age = 0
    @State private var voices: [AVSpeechSynthesisVoice] = []

    var body: some View {
        NavigationStack {
            Form {
                Section("Pet") {
                    TextField("Tên Pet (mặc định Kitty)", text: $petName)
                }
                Section {
                    TextField("Kitty gọi bạn là (Boss, Sen, Công chúa…)", text: $callName)
                    Picker("Bạn là", selection: $genderRaw) {
                        ForEach(PetAddress.Gender.allCases) { item in Text(item.title).tag(item.rawValue) }
                    }
                    HStack {
                        Text("Tuổi")
                        TextField("chưa nói", value: Binding<Int?>(get: { age > 0 ? age : nil }, set: { age = min(110, max(0, $0 ?? 0)) }), format: .number)
                            .keyboardType(.numberPad).multilineTextAlignment(.trailing)
                    }
                } header: { Text("Kitty gọi bạn") } footer: {
                    Text("Chỉ lưu trên iPhone này. Kitty dùng cách gọi, giới tính và tuổi để nói chuyện cho hợp. Bạn cũng có thể nói \"gọi tớ là …\".")
                }
                Section {
                    Toggle("Pet tự chơi khi rảnh", isOn: $autoPlay)
                    Toggle("Đồ họa đẹp (bóng mềm, nét cao)", isOn: $highQuality)
                    // 22/12/2026: nút xoay 360° chuyển từ thanh trên vào đây (Home chỉ còn Store và Cài đặt).
                    Toggle("Xoay 360° và phóng to Pet", isOn: Binding(get: { pet.inspect }, set: { on in
                        if on != pet.inspect { pet.toggleInspect() }
                    }))
                }
                Section {
                    Toggle("Pet nói thành tiếng", isOn: $voiceOn)
                    Text("Tắt thì Home hiện ô nhắn chữ để gõ cho Kitty.").font(.footnote).foregroundColor(.secondary)
                    if voices.isEmpty {
                        Text("Máy chưa có giọng tiếng Việt. Vào Cài đặt > Trợ năng > Nội dung được đọc > Giọng nói > Tiếng Việt để tải miễn phí.")
                            .font(.footnote).foregroundColor(.secondary)
                    } else {
                        Picker("Giọng", selection: $voiceId) {
                            Text("Tự chọn giọng tốt nhất").tag("")
                            ForEach(voices, id: \.identifier) { voice in
                                Text("\(voice.name) · \(PetVoice.qualityName(voice))").tag(voice.identifier)
                            }
                        }
                    }
                    VStack(alignment: .leading) {
                        Text("Tốc độ nói").font(.footnote)
                        Slider(value: $rate, in: 0.38...0.6)
                    }
                    VStack(alignment: .leading) {
                        Text("Giọng cao (giọng mèo)").font(.footnote)
                        Slider(value: $pitch, in: 0.9...1.6)
                    }
                    Button("Nghe thử giọng") { pet.pushPet("Chào Sen! \(pet.name) nói thế này có dễ thương không?", speak: true) }
                } header: { Text("Giọng nói") } footer: {
                    Text("Giọng tự nhiên nhất là giọng Nâng cao hoặc Cao cấp: tải miễn phí trong Cài đặt iPhone > Trợ năng > Nội dung được đọc > Giọng nói > Tiếng Việt.")
                }
                Section("Trí tuệ của Kitty (miễn phí, ưu tiên offline)") {
                    row("Bộ não Kitty offline", "Luôn bật")
                    row("AI có sẵn của Apple", PetBrain.appleAIStatus)
                    row("AI mã nguồn mở trên máy", PetLocalLLM.shared.statusText)
                    row("Gemini qua Firebase", PetCloudAI.shared.status)
                    Toggle("Hỏi Gemini khi Kitty chưa biết (cần mạng)", isOn: $cloudOn)
                    row("Nghe giọng nói", PetVoice.onDeviceListening)
                    row("Máy chủ riêng", "Không dùng")
                }
                LocalAISection(llm: PetLocalLLM.shared)
                MemorySection(memory: pet.memory, petName: pet.name)
                GrowthSection(memory: pet.memory, petName: pet.name)
                // 23/12/2026 (chủ dự án: bỏ các nút vui chơi): chỉ là gợi ý để Sen nói hoặc nhắn, không có nút bấm.
                Section("Bạn có thể nói với Kitty") {
                    Text(["Kitty nhảy đi", "Kitty đeo kính râm", "Kitty cởi kính", "Gọi tớ là Boss", "Tớ 25 tuổi", "Khi tớ nói bùm chíu thì Kitty nhảy múa", "Dạy Kitty chào: Chào buổi sáng Boss", "Kitty hát bài Hãy Trao Cho Anh", "Tra cứu mèo Ba Tư", "Sao Hỏa là gì?", "Kitty nhớ gì về tớ?", "Hôm nay thứ mấy?",
                          "Mở YouTube tìm nhạc thiếu nhi", "Tìm cách nấu phở", "Bật đèn pin", "Hẹn giờ 5 phút", "Kể chuyện cười đi"]
                        .map { "\u{201C}\($0)\u{201D}" }.joined(separator: "  ·  "))
                        .font(.footnote).foregroundColor(.secondary)
                    Text("Kitty còn tự biểu cảm: mừng khi bạn quay lại, ngại khi được khen, ngạc nhiên, chóng mặt khi lắc máy, nhắc sạc khi pin yếu, ngáp lúc khuya, buồn khi lâu không ai chơi.")
                        .font(.footnote).foregroundColor(.secondary)
                }
                Section("iPhone không cho app làm") {
                    Text("Tắt hay khóa màn hình, chỉnh âm lượng, mở camera, gọi điện hay nhắn tin thay bạn. Khi bạn bảo \"tắt màn hình\", Kitty đi ngủ, giảm sáng thấp nhất và làm tối màn hình; máy vẫn tự khóa theo Khóa tự động.")
                        .font(.footnote).foregroundColor(.secondary)
                }
                Section("Bản thử") {
                    row("Phiên bản", "Kitty Pet iOS Demo \(Self.appVersion)")
                    row("Giờ ngủ của Pet", "23:00 – 06:00")
                    Text("Bản này chỉ có Home và Outhome (Kitty nổi ra ngoài bằng cửa sổ hình trong hình).")
                        .font(.footnote).foregroundColor(.secondary)
                }
            }
            .navigationTitle("Cài đặt")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar { ToolbarItem(placement: .confirmationAction) { Button("Xong") { dismiss() } } }
            .onAppear {
                voices = PetVoice.vietnameseVoices()
                NSLog("KittyPetBridge settings version=%@", Self.appVersion)
            }
        }
    }

    /// Số bản thật của app (Info.plist), thay cho số ghi cứng.
    static var appVersion: String {
        Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "?"
    }

    private func row(_ title: String, _ value: String) -> some View {
        HStack(alignment: .firstTextBaseline) {
            Text(title)
            Spacer()
            Text(value).foregroundColor(.secondary).multilineTextAlignment(.trailing).font(.footnote)
        }
    }
}

// MARK: - Bộ não AI mã nguồn mở (23/12/2026)

/// Tải, bật tắt, xoá mô hình Qwen2.5 0.5B chạy trên máy. Không tải sẵn để app nhẹ; tải một lần là dùng offline.
struct LocalAISection: View {
    @ObservedObject var llm: PetLocalLLM
    @AppStorage(PetLocalLLM.enabledKey) private var on = true

    var body: some View {
        Section {
            row("Trạng thái", llm.statusText)
            if PetLocalLLM.available {
                switch llm.state {
                case .notDownloaded, .failed:
                    Button("Tải bộ não (khoảng \(PetLocalLLM.approxMB) MB, nên dùng Wi‑Fi)") { llm.startDownload() }
                case .downloading(let progress):
                    ProgressView(value: progress)
                    Button("Dừng tải", role: .cancel) { llm.cancelDownload() }
                case .ready:
                    Toggle("Dùng AI mở khi Kitty chưa biết", isOn: $on)
                    Button("Xoá bộ não khỏi máy", role: .destructive) { llm.deleteModel() }
                }
            }
        } header: { Text("Bộ não AI mã nguồn mở (offline)") } footer: {
            Text("\(PetLocalLLM.modelName), giấy phép Apache 2.0, chạy bằng llama.cpp (MIT) ngay trên iPhone: không máy chủ, không phí, câu nói không gửi đi. Tải một lần từ kho Hugging Face chính thức của Qwen, sau đó dùng được khi tắt mạng. Khi bật Gemini: câu tra cứu, câu \"… là gì\", \"… là ai\" và giới thiệu bài hát được hỏi Gemini trước; câu khác chỉ hỏi khi AI trên máy chưa trả lời được.")
        }
    }

    private func row(_ title: String, _ value: String) -> some View {
        HStack(alignment: .firstTextBaseline) {
            Text(title)
            Spacer()
            Text(value).foregroundColor(.secondary).multilineTextAlignment(.trailing).font(.footnote)
        }
    }
}

// MARK: - Kitty đã học (23/12/2026)

/// Điều Kitty học được về Sen, lưu trên máy. Sen xoá từng điều hoặc xoá hết.
/// Kitty lớn lên mỗi ngày (0.5.0, 24/12/2026): độ thân, chiêu được dạy, câu chào riêng, cấp động tác. Xoá từng mục được.
struct GrowthSection: View {
    @ObservedObject var memory: PetMemory
    let petName: String

    var body: some View {
        Section {
            HStack {
                Text("Độ thân").foregroundColor(.secondary)
                Spacer()
                Text("\(memory.bondName) · \(memory.daysTogether) ngày chơi cùng")
            }
            .font(.footnote)
            if let greeting = memory.greeting {
                HStack {
                    VStack(alignment: .leading, spacing: 2) {
                        Text("Câu chào bạn dạy").font(.caption).foregroundColor(.secondary)
                        Text(greeting)
                    }
                    Spacer()
                    Button { memory.forgetGreeting() } label: { Image(systemName: "xmark.circle.fill").foregroundColor(.gray) }
                        .buttonStyle(.borderless)
                }
            }
            ForEach(memory.tricks) { trick in
                HStack {
                    VStack(alignment: .leading, spacing: 2) {
                        Text("Khi bạn nói \u{201C}\(trick.phrase)\u{201D}").font(.caption).foregroundColor(.secondary)
                        Text([trick.action.flatMap(PetAction.init(rawValue:))?.title, trick.line.map { "nói \u{201C}\($0)\u{201D}" }]
                            .compactMap { $0 }.joined(separator: " và "))
                    }
                    Spacer()
                    Text("cấp \(trick.level)").font(.caption2).foregroundColor(.secondary)
                    Button { memory.forgetTrick(trick) } label: { Image(systemName: "xmark.circle.fill").foregroundColor(.gray) }
                        .buttonStyle(.borderless)
                }
            }
            let skills = memory.skillList.filter { $0.1 > 1 }
            if !skills.isEmpty {
                Text(skills.map { "\($0.0.title) cấp \($0.1)" }.joined(separator: "  ·  ")).font(.footnote)
            }
        } header: { Text("\(petName) lớn lên mỗi ngày") } footer: {
            Text("Dạy bằng câu \u{201C}Khi tớ nói … thì Kitty …\u{201D} hoặc \u{201C}Dạy Kitty chào: …\u{201D}. \(petName) hỏi lại, bạn nói \u{201C}đúng rồi\u{201D} thì mới nhớ. Động tác bạn bảo nhiều ngày sẽ lên cấp, từ cấp 3 \(petName) làm thêm một động tác nối tiếp. Tắt app mở lại vẫn nhớ.")
        }
    }
}

struct MemorySection: View {
    @ObservedObject var memory: PetMemory
    let petName: String
    @State private var confirmClear = false

    var body: some View {
        Section {
            if memory.isEmpty {
                Text("\(petName) chưa học được gì. Bạn kể \"tên tớ là …\", \"gọi tớ là …\", \"tớ thích …\" hoặc \"nhớ giúp tớ …\" nhé.")
                    .font(.footnote).foregroundColor(.secondary)
            }
            ForEach(memory.store.facts.sorted { $0.updated > $1.updated }) { fact in
                HStack {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(Self.label(fact.kind)).font(.caption).foregroundColor(.secondary)
                        Text(fact.value)
                    }
                    Spacer()
                    if fact.count > 1 { Text("nhắc \(fact.count) lần").font(.caption2).foregroundColor(.secondary) }
                    Button { memory.forget(fact) } label: { Image(systemName: "xmark.circle.fill").foregroundColor(.gray) }
                        .buttonStyle(.borderless)
                }
            }
            if !memory.habitHours.isEmpty {
                row("Giờ bạn hay ghé", memory.habitHours.map { "\($0) giờ" }.joined(separator: ", "))
            }
            if !memory.favoriteActions.isEmpty {
                row("Bạn hay bảo", memory.favoriteActions.map(\.title).joined(separator: ", "))
            }
            if !memory.isEmpty {
                Button("Xoá hết điều Kitty đã học", role: .destructive) { confirmClear = true }
                    .confirmationDialog("Xoá hết điều \(petName) đã học về bạn?", isPresented: $confirmClear, titleVisibility: .visible) {
                        Button("Xoá hết", role: .destructive) { memory.clearAll() }
                    }
            }
        } header: { Text("\(petName) đã học (lưu trên máy)") } footer: {
            Text("Chỉ lưu trên iPhone này, không gửi đi, không sao lưu lên iCloud. Kitty không ghi mật khẩu, mã OTP hay số tài khoản.")
        }
    }

    private static func label(_ kind: PetMemory.Fact.Kind) -> String {
        switch kind {
        case .name: return "Tên bạn"
        case .like: return "Bạn thích"
        case .dislike: return "Bạn không thích"
        case .birthday: return "Sinh nhật"
        case .note: return "Nhờ nhớ"
        }
    }

    private func row(_ title: String, _ value: String) -> some View {
        HStack(alignment: .firstTextBaseline) {
            Text(title)
            Spacer()
            Text(value).foregroundColor(.secondary).multilineTextAlignment(.trailing).font(.footnote)
        }
    }
}
