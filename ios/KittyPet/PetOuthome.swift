import AVFoundation
import AVKit
import SwiftUI
import UIKit

/// Outhome trên iPhone (22/12/2026, chủ dự án: "bắt buộc cho OutHome, vì không out nó giống các phiên bản thị trường").
///
/// iPhone không cho app vẽ đè lên ứng dụng khác như Android (không có quyền "hiển thị trên ứng dụng khác").
/// Cách gần nhất, miễn phí, không cần tài khoản Apple trả phí: cửa sổ nổi Picture in Picture (PiP) của iOS.
/// Khi Sen bật Outhome, app quay vài giây Kitty đang chuyển động trên trang 3D (ảnh chụp từ WKWebView), ghép thành
/// đoạn video lặp tới lui liền mạch, rồi mở cửa sổ PiP: Kitty nổi trên màn hình chính và trên mọi app khác,
/// kéo đi góc nào cũng được. Chạm cửa sổ để quay lại app; đóng cửa sổ hoặc chạm Outhome lần nữa là Kitty về Home.
/// Giới hạn của iPhone: trong cửa sổ PiP không chạm Pet được, Pet không nói (video không tiếng).
@MainActor
final class PetOuthome: NSObject, ObservableObject {
    enum Phase: Equatable { case off, preparing, on }
    @Published private(set) var phase: Phase = .off

    /// Lớp video cho PiP phải nằm trong cửa sổ app; HomeView đặt khung nhỏ này (gần như trong suốt) vào cảnh.
    let host = UIView(frame: CGRect(x: 0, y: 0, width: 4, height: 4))
    private var player: AVQueuePlayer?
    private var looper: AVPlayerLooper?
    private var playerLayer: AVPlayerLayer?
    private var pip: AVPictureInPictureController?
    private var possible: NSKeyValueObservation?

    static var supported: Bool { AVPictureInPictureController.isPictureInPictureSupported() }

    private nonisolated static let side = 360          // cạnh video (điểm ảnh)
    private nonisolated static let frames = 30         // khoảng 2,5 giây chụp
    private nonisolated static let fps: Int32 = 12

    /// Chạm nút Outhome: đang ở ngoài thì gọi về, đang ở Home thì đưa ra ngoài.
    func toggle(pet: PetController) async {
        switch phase {
        case .preparing: return
        case .on:
            stop()
            pet.pushPet("\(pet.name) về Home rồi nè!", speak: true)
        case .off:
            await start(pet: pet)
        }
    }

    private weak var pet: PetController?

    private func start(pet: PetController) async {
        self.pet = pet
        guard Self.supported else {
            NSLog("KittyPetBridge outhome pip=unsupported")
            // Máy ảo không có cửa sổ nổi: vẫn thử phần chụp Kitty và làm video vòng lặp để biết phần này chạy.
            if CommandLine.arguments.contains("-demoOuthome"), pet.ready, let bridge = pet.web {
                var shots: [UIImage] = []
                for _ in 0..<Self.frames {
                    if let image = await bridge.snapshotPet() { shots.append(image) }
                    try? await Task.sleep(nanoseconds: 1_000_000_000 / UInt64(Self.fps))
                }
                let url = shots.count >= 6 ? await Self.writeLoop(shots) : nil
                NSLog("KittyPetBridge outhome video=%@ frames=%ld", url == nil ? "failed" : "ok", shots.count)
            }
            pet.pushPet("Máy này chưa cho cửa sổ nổi Picture in Picture nên \(pet.name) chưa ra ngoài được.", speak: true)
            return
        }
        guard pet.ready, let bridge = pet.web else {
            pet.pushPet("\(pet.name) đang chuẩn bị, Sen chạm Outhome lại sau chút nhé.", speak: false)
            return
        }
        phase = .preparing
        NSLog("KittyPetBridge outhome phase=preparing")
        pet.play(.hello, line: "\(pet.name) chuẩn bị ra ngoài chơi nè!")
        var shots: [UIImage] = []
        for _ in 0..<Self.frames {
            if let image = await bridge.snapshotPet() { shots.append(image) }
            try? await Task.sleep(nanoseconds: 1_000_000_000 / UInt64(Self.fps))
        }
        guard shots.count >= 6, let url = await Self.writeLoop(shots) else {
            phase = .off
            NSLog("KittyPetBridge outhome failed=frames count=%d", shots.count)
            pet.pushPet("\(pet.name) chưa ra ngoài được, Sen thử lại nhé.", speak: true)
            return
        }
        try? AVAudioSession.sharedInstance().setCategory(.playback, mode: .moviePlayback, options: [.mixWithOthers])
        try? AVAudioSession.sharedInstance().setActive(true)
        let item = AVPlayerItem(url: url)
        let queue = AVQueuePlayer()
        queue.isMuted = true
        looper = AVPlayerLooper(player: queue, templateItem: item)
        player = queue
        let layer = AVPlayerLayer(player: queue)
        layer.frame = host.bounds
        layer.videoGravity = .resizeAspect
        host.layer.sublayers?.forEach { $0.removeFromSuperlayer() }
        host.layer.addSublayer(layer)
        playerLayer = layer
        queue.play()
        guard let controller = AVPictureInPictureController(playerLayer: layer) else {
            stop()
            pet.pushPet("Cửa sổ nổi chưa mở được, Sen thử lại nhé.", speak: true)
            return
        }
        controller.delegate = self
        controller.requiresLinearPlayback = true
        // Sen về màn hình chính khi đang bật Outhome thì cửa sổ vẫn tự nổi.
        controller.canStartPictureInPictureAutomaticallyFromInline = true
        pip = controller
        possible = controller.observe(\.isPictureInPicturePossible, options: [.initial, .new]) { [weak self] c, _ in
            guard c.isPictureInPicturePossible else { return }
            Task { @MainActor in
                guard let self, self.phase == .preparing else { return }
                c.startPictureInPicture()
            }
        }
        // Không mở được trong 5 giây thì thôi, báo cho Sen.
        Task { @MainActor [weak self] in
            try? await Task.sleep(nanoseconds: 5_000_000_000)
            guard let self, self.phase == .preparing else { return }
            NSLog("KittyPetBridge outhome failed=pip_timeout")
            self.stop()
            pet.pushPet("Cửa sổ nổi chưa mở được, Sen thử lại nhé.", speak: true)
        }
    }

    func stop() {
        possible = nil
        if let pip, pip.isPictureInPictureActive { pip.stopPictureInPicture() }
        pip = nil
        player?.pause()
        looper = nil
        player = nil
        playerLayer?.removeFromSuperlayer()
        playerLayer = nil
        phase = .off
        NSLog("KittyPetBridge outhome phase=off")
    }

    // MARK: Ghép ảnh thành video lặp

    /// Ghép ảnh trên nền hồng của phòng, chạy tới rồi lùi lại để vòng lặp không bị giật.
    private static func writeLoop(_ shots: [UIImage]) async -> URL? {
        let sequence = shots + shots.reversed().dropFirst().dropLast()
        return await Task.detached(priority: .userInitiated) { () -> URL? in
            let url = FileManager.default.temporaryDirectory.appendingPathComponent("kitty_outhome.mp4")
            try? FileManager.default.removeItem(at: url)
            guard let writer = try? AVAssetWriter(outputURL: url, fileType: .mp4) else { return nil }
            let input = AVAssetWriterInput(mediaType: .video, outputSettings: [
                AVVideoCodecKey: AVVideoCodecType.h264, AVVideoWidthKey: side, AVVideoHeightKey: side,
            ])
            input.expectsMediaDataInRealTime = false
            let adaptor = AVAssetWriterInputPixelBufferAdaptor(assetWriterInput: input, sourcePixelBufferAttributes: [
                kCVPixelBufferPixelFormatTypeKey as String: kCVPixelFormatType_32BGRA,
                kCVPixelBufferWidthKey as String: side, kCVPixelBufferHeightKey as String: side,
            ])
            guard writer.canAdd(input) else { return nil }
            writer.add(input)
            guard writer.startWriting() else { return nil }
            writer.startSession(atSourceTime: .zero)
            for (index, image) in sequence.enumerated() {
                while !input.isReadyForMoreMediaData { usleep(2_000) }
                guard let buffer = pixelBuffer(image) else { continue }
                adaptor.append(buffer, withPresentationTime: CMTime(value: CMTimeValue(index), timescale: fps))
            }
            input.markAsFinished()
            await writer.finishWriting()
            return writer.status == .completed ? url : nil
        }.value
    }

    private nonisolated static func pixelBuffer(_ image: UIImage) -> CVPixelBuffer? {
        var buffer: CVPixelBuffer?
        let attrs = [kCVPixelBufferCGImageCompatibilityKey: true, kCVPixelBufferCGBitmapContextCompatibilityKey: true] as CFDictionary
        guard CVPixelBufferCreate(kCFAllocatorDefault, side, side, kCVPixelFormatType_32BGRA, attrs, &buffer) == kCVReturnSuccess,
              let buffer else { return nil }
        CVPixelBufferLockBaseAddress(buffer, [])
        defer { CVPixelBufferUnlockBaseAddress(buffer, []) }
        guard let context = CGContext(data: CVPixelBufferGetBaseAddress(buffer), width: side, height: side, bitsPerComponent: 8,
                                      bytesPerRow: CVPixelBufferGetBytesPerRow(buffer), space: CGColorSpaceCreateDeviceRGB(),
                                      bitmapInfo: CGImageAlphaInfo.premultipliedFirst.rawValue | CGBitmapInfo.byteOrder32Little.rawValue)
        else { return nil }
        let rect = CGRect(x: 0, y: 0, width: side, height: side)
        // Nền hồng nhạt của phòng mèo hồng, Pet trong suốt vẽ đè lên.
        context.setFillColor(UIColor(red: 1.0, green: 0.86, blue: 0.92, alpha: 1).cgColor)
        context.fill(rect)
        if let cg = image.cgImage { context.draw(cg, in: rect) }
        return buffer
    }
}

extension PetOuthome: AVPictureInPictureControllerDelegate {
    nonisolated func pictureInPictureControllerDidStartPictureInPicture(_ controller: AVPictureInPictureController) {
        Task { @MainActor in
            self.phase = .on
            NSLog("KittyPetBridge outhome phase=on pip=started")
        }
    }

    nonisolated func pictureInPictureController(_ controller: AVPictureInPictureController,
                                                failedToStartPictureInPictureWithError error: Error) {
        Task { @MainActor in
            NSLog("KittyPetBridge outhome failed=%@", error.localizedDescription)
            guard self.phase != .off else { return }  // hết 5 giây chờ đã báo rồi
            self.stop()
            self.pet?.pushPet("Cửa sổ nổi chưa mở được, Sen thử lại nhé.", speak: true)
        }
    }

    nonisolated func pictureInPictureControllerDidStopPictureInPicture(_ controller: AVPictureInPictureController) {
        // Sen đóng cửa sổ nổi: Kitty về Home.
        Task { @MainActor in if self.phase != .preparing { self.stop() } }
    }

    nonisolated func pictureInPictureController(_ controller: AVPictureInPictureController,
            restoreUserInterfaceForPictureInPictureStopWithCompletionHandler completionHandler: @escaping (Bool) -> Void) {
        // Sen chạm nút quay lại trong cửa sổ: iPhone mở lại app.
        completionHandler(true)
    }
}

/// Chỗ đặt lớp video PiP trong cảnh SwiftUI (nhỏ, gần như trong suốt, không nhận chạm).
struct OuthomeHost: UIViewRepresentable {
    let view: UIView
    func makeUIView(context: Context) -> UIView { view }
    func updateUIView(_ view: UIView, context: Context) {}
}
