import CoreMotion
import Foundation

/// Nhận biết Sen lắc máy (23/12/2026, biểu cảm "chóng mặt"). Dùng gia tốc kế có sẵn, không cần xin quyền, chỉ chạy
/// khi app đang mở. Máy ảo không có gia tốc kế nên không làm gì.
final class PetShake {
    private let motion = CMMotionManager()
    private var hits: [Date] = []
    var onShake: (@MainActor () -> Void)?

    func start() {
        guard motion.isAccelerometerAvailable, !motion.isAccelerometerActive else { return }
        motion.accelerometerUpdateInterval = 0.1
        motion.startAccelerometerUpdates(to: .main) { [weak self] data, _ in
            guard let self, let a = data?.acceleration else { return }
            // Đứng yên là khoảng 1g; lắc mạnh vượt 2,2g. Ba lần trong 1,2 giây mới tính là lắc.
            guard (a.x * a.x + a.y * a.y + a.z * a.z).squareRoot() > 2.2 else { return }
            let now = Date()
            self.hits = self.hits.filter { now.timeIntervalSince($0) < 1.2 } + [now]
            guard self.hits.count >= 3 else { return }
            self.hits.removeAll()
            if let handler = self.onShake { Task { @MainActor in handler() } }
        }
    }

    func stop() {
        if motion.isAccelerometerActive { motion.stopAccelerometerUpdates() }
        hits.removeAll()
    }
}
