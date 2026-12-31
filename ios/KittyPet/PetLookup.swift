import AVFoundation
import Foundation

/// Hát (0.5.0, 24/12/2026, chủ dự án: "Kỹ năng của pet không chỉ là voice, nó dùng api để tra cứu thông tin,
/// bài hát và nó hát được voice thật"; "phần tra cứu này cho dùng internet AI gemini").
/// - Tra cứu thông tin và giới thiệu bài hát: Gemini qua Firebase (PetCloudAI), không ở file này.
/// - Đoạn hát: iTunes Search API của Apple (miễn phí, không cần key) cho tên bài, ca sĩ và đoạn nghe thử 30 giây bằng giọng hát
///   thật của ca sĩ. Đây không phải giọng của Kitty: iPhone không có cách miễn phí để Kitty tự hát bằng giọng riêng.
/// Không có mạng hoặc không tìm thấy thì trả nil, Kitty trả lời như cũ. Không key, không máy chủ riêng, không tốn phí.
@MainActor
final class PetLookup {
    static let shared = PetLookup()

    struct Song: Equatable {
        let title: String
        let artist: String
        let preview: URL
    }

    private let session: URLSession = {
        let config = URLSessionConfiguration.ephemeral
        config.timeoutIntervalForRequest = 6
        config.timeoutIntervalForResource = 10
        return URLSession(configuration: config)
    }()

    // MARK: Bài hát (iTunes Search API)

    /// Bài khớp nhất có đoạn nghe thử. Tìm ở kho Việt Nam trước, không có thì kho quốc tế.
    func song(_ query: String) async -> Song? {
        let q = query.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !q.isEmpty, q.count <= 80 else { return nil }
        for country in ["VN", "US"] {
            let address = "https://itunes.apple.com/search?media=music&entity=song&limit=3&country=\(country)&term=" + PetBrain.encode(q)
            guard let url = URL(string: address),
                  let data = await get(url),
                  let json = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
                  let results = json["results"] as? [[String: Any]] else { continue }
            for item in results {
                if let title = item["trackName"] as? String, let artist = item["artistName"] as? String,
                   let raw = item["previewUrl"] as? String, let preview = URL(string: raw), preview.scheme == "https" {
                    NSLog("KittyPetBridge song found=yes preview=yes store=%@", country)
                    return Song(title: title, artist: artist, preview: preview)
                }
            }
        }
        NSLog("KittyPetBridge song found=no")
        return nil
    }

    // MARK: Phát đoạn hát

    private var player: AVPlayer?
    private var endObserver: NSObjectProtocol?
    private(set) var playing = false
    var onFinished: (@MainActor () -> Void)?

    func play(_ song: Song) {
        stop()
        let session = AVAudioSession.sharedInstance()
        try? session.setCategory(.playback, mode: .default, options: [])
        try? session.setActive(true)
        let item = AVPlayerItem(url: song.preview)
        let player = AVPlayer(playerItem: item)
        self.player = player
        playing = true
        endObserver = NotificationCenter.default.addObserver(forName: .AVPlayerItemDidPlayToEndTime, object: item, queue: .main) { [weak self] _ in
            Task { @MainActor in self?.finish() }
        }
        player.play()
        NSLog("KittyPetBridge song play=started")
    }

    /// Dừng hát (Sen chạm Kitty, bấm Mic, rời app).
    func stop() {
        guard player != nil else { return }
        player?.pause()
        player = nil
        if let endObserver { NotificationCenter.default.removeObserver(endObserver) }
        endObserver = nil
        let was = playing
        playing = false
        if was { NSLog("KittyPetBridge song play=stopped") }
    }

    private func finish() {
        stop()
        NSLog("KittyPetBridge song play=ended")
        onFinished?()
    }

    private func get(_ url: URL) async -> Data? {
        do {
            let (data, response) = try await session.data(from: url)
            guard (response as? HTTPURLResponse)?.statusCode == 200 else { return nil }
            return data
        } catch {
            return nil
        }
    }
}
