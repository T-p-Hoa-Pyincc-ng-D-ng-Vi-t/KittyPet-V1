import SwiftUI

/// Đồ trang trí miễn phí trong phòng (decor không bán, chủ dự án 17/12/2026). Vị trí tính theo phần của khung phòng 9:16:
/// [centerX] tâm ngang, [bottomY] đáy món đồ, [height] chiều cao món đồ. Không món nào nằm giữa thảm (chỗ Pet đứng).
/// 28/12/2026 (chủ dự án: "bỏ chế độ noel và toàn bộ noel"): bỏ cây thông, hộp quà, vòng hoa, người tuyết, dây đèn, tuyết rơi
/// và ảnh Noel; còn bóng bay. Lưu trữ cũ có tên món Noel thì decode tự bỏ qua.
enum RoomDecor: String, CaseIterable, Identifiable {
    case balloons
    var id: String { rawValue }

    var title: String {
        switch self {
        case .balloons: return "Bóng bay"
        }
    }

    var symbol: String {
        switch self {
        case .balloons: return "balloon.2.fill"
        }
    }

    var place: (centerX: CGFloat, bottomY: CGFloat, height: CGFloat) {
        switch self {
        case .balloons: return (0.82, 0.55, 0.2)
        }
    }

    static func image(_ name: String) -> UIImage? {
        guard let url = Bundle.main.resourceURL?.appendingPathComponent(name) else { return nil }
        return UIImage(contentsOfFile: url.path)
    }

    static func decode(_ raw: String) -> Set<RoomDecor> { Set(raw.split(separator: ",").compactMap { RoomDecor(rawValue: String($0)) }) }
    static func encode(_ set: Set<RoomDecor>) -> String { set.map(\.rawValue).sorted().joined(separator: ",") }
}

/// Vẽ đồ trang trí đang bật, sau ảnh phòng và trước Pet. Không nhận chạm.
struct RoomDecorLayer: View {
    let shown: Set<RoomDecor>
    let active: Bool

    var body: some View {
        GeometryReader { geo in
            ZStack(alignment: .topLeading) {
                ForEach(RoomDecor.allCases.filter { shown.contains($0) }) { item in
                    let p = item.place
                    let h = geo.size.height * p.height
                    Group {
                        switch item {
                        case .balloons: Balloons(active: active).frame(width: h * 0.75, height: h)
                        }
                    }
                    .position(x: geo.size.width * p.centerX, y: geo.size.height * p.bottomY - h / 2)
                }
            }
        }
        .allowsHitTesting(false)
    }
}

/// Chùm bóng bay pastel đung đưa nhẹ.
private struct Balloons: View {
    let active: Bool
    var body: some View {
        TimelineView(.animation(minimumInterval: 1.0 / 20, paused: !active)) { context in
            let t = context.date.timeIntervalSinceReferenceDate
            Canvas { ctx, size in
                let specs: [(CGFloat, CGFloat, Color)] = [(0.3, 0.12, .pink), (0.62, 0.05, Color(red: 0.75, green: 0.65, blue: 1)), (0.48, 0.26, .mint)]
                let knot = CGPoint(x: size.width * 0.5, y: size.height)
                for (i, spec) in specs.enumerated() {
                    let sway = CGFloat(sin(t * 1.1 + Double(i))) * size.width * 0.04
                    let w = size.width * 0.42, h = w * 1.2
                    let c = CGPoint(x: size.width * spec.0 + sway, y: size.height * spec.1 + h / 2)
                    var string = Path(); string.move(to: CGPoint(x: c.x, y: c.y + h / 2))
                    string.addQuadCurve(to: knot, control: CGPoint(x: c.x - sway * 2, y: (c.y + knot.y) / 2))
                    ctx.stroke(string, with: .color(.white.opacity(0.8)), lineWidth: 1)
                    let rect = CGRect(x: c.x - w / 2, y: c.y - h / 2, width: w, height: h)
                    ctx.fill(Path(ellipseIn: rect), with: .linearGradient(Gradient(colors: [spec.2.opacity(0.95), spec.2.opacity(0.7)]),
                                                                          startPoint: rect.origin, endPoint: CGPoint(x: rect.maxX, y: rect.maxY)))
                    ctx.fill(Path(ellipseIn: CGRect(x: rect.minX + w * 0.2, y: rect.minY + h * 0.15, width: w * 0.22, height: h * 0.18)),
                             with: .color(.white.opacity(0.55)))
                }
            }
        }
    }
}

/// Ánh sáng phòng theo giờ: sáng tự nhiên ban ngày, ấm lúc chiều tối, xanh dịu ban đêm.
enum RoomLight {
    static func tint(_ date: Date = Date()) -> (Color, Double) {
        let hour = Calendar.current.component(.hour, from: date)
        switch hour {
        case 6..<16: return (.clear, 0)
        case 16..<19: return (Color(red: 1, green: 0.6, blue: 0.3), 0.14)
        case 19..<23: return (Color(red: 0.35, green: 0.3, blue: 0.7), 0.16)
        default: return (Color(red: 0.1, green: 0.12, blue: 0.35), 0.32)
        }
    }
}

/// Hiệu ứng cảm xúc quanh đầu Pet: giận (💢), khóc (giọt nước mắt), nhạc, tim, zzz, lấp lánh, đồ ăn, bóng đèn ý tưởng.
struct PetEffectLayer: View {
    let effect: PetEffect?
    let active: Bool
    let started: Date

    var body: some View {
        GeometryReader { geo in
            if let effect {
                TimelineView(.animation(minimumInterval: 1.0 / 30, paused: !active)) { context in
                    let t = context.date.timeIntervalSince(started)
                    let head = CGPoint(x: geo.size.width * 0.5, y: geo.size.height * 0.40)
                    let unit = geo.size.width * 0.13
                    ZStack { particles(effect, t: t, head: head, unit: unit) }
                        .frame(width: geo.size.width, height: geo.size.height)
                }
                .transition(.opacity)
            }
        }
        .allowsHitTesting(false)
    }

    @ViewBuilder
    private func particles(_ effect: PetEffect, t: Double, head: CGPoint, unit: CGFloat) -> some View {
        switch effect {
        case .anger:
            let pulse = 1 + 0.18 * sin(t * 10)
            Text("💢").font(.system(size: unit * 1.3)).scaleEffect(pulse)
                .position(x: head.x + unit * 1.25, y: head.y - unit * 1.9)
            Text("💢").font(.system(size: unit * 0.85)).scaleEffect(2 - pulse)
                .position(x: head.x - unit * 1.35, y: head.y - unit * 1.5)
        case .tears:
            ForEach(0..<6, id: \.self) { i in
                let side: CGFloat = i % 2 == 0 ? -1 : 1
                let phase = (t * 1.1 + Double(i) * 0.33).truncatingRemainder(dividingBy: 1)
                Image(systemName: "drop.fill").font(.system(size: unit * 0.5))
                    .foregroundStyle(LinearGradient(colors: [Color(red: 0.7, green: 0.9, blue: 1), Color(red: 0.2, green: 0.55, blue: 1)], startPoint: .top, endPoint: .bottom))
                    .shadow(color: .white, radius: 2)
                    .opacity(1 - phase)
                    .position(x: head.x + side * (unit * 0.55 + CGFloat(phase) * unit * 0.9),
                              y: head.y - unit * 0.6 + CGFloat(phase * phase) * unit * 2.2)
            }
        case .notes, .hearts, .zzz, .sparkles, .food, .idea:
            let symbols: [String] = {
                switch effect {
                case .notes: return ["music.note", "music.quarternote.3", "music.note"]
                case .hearts: return ["heart.fill", "heart.fill", "sparkle"]
                case .zzz: return ["zzz", "moon.fill", "zzz"]
                case .sparkles: return ["sparkles", "star.fill", "sparkle"]
                case .food: return ["fish.fill", "takeoutbag.and.cup.and.straw.fill", "fish.fill"]
                default: return ["lightbulb.max.fill", "questionmark", "sparkle"]
                }
            }()
            let color: Color = {
                switch effect {
                case .notes: return Color(red: 0.55, green: 0.4, blue: 0.95)
                case .hearts: return .pink
                case .zzz: return Color(red: 0.55, green: 0.6, blue: 0.95)
                case .food: return .orange
                default: return .yellow
                }
            }()
            ForEach(0..<5, id: \.self) { i in
                let phase = (t * 0.45 + Double(i) * 0.2).truncatingRemainder(dividingBy: 1)
                let side: CGFloat = i % 2 == 0 ? 1 : -1
                Image(systemName: symbols[i % symbols.count]).font(.system(size: unit * (0.55 + 0.1 * CGFloat(i % 3)), weight: .bold))
                    .foregroundStyle(color)
                    .shadow(color: .white.opacity(0.9), radius: 3)
                    .opacity(phase < 0.15 ? phase / 0.15 : 1 - phase)
                    .position(x: head.x + side * unit * (0.9 + 0.5 * CGFloat(i % 3)) + CGFloat(sin(phase * 6 + Double(i))) * unit * 0.2,
                              y: head.y - unit * 1.2 - CGFloat(phase) * unit * 2)
            }
        }
    }
}
