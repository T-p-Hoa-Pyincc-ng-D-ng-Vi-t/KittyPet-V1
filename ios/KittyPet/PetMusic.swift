import AVFoundation
import MediaPlayer

/// Nhận biết Sen đang nghe nhạc (iOS Demo 22/12/2026, chủ dự án: "các cách nhận biết ví dụ user nghe nhạc action nhảy nhẹ
/// một chút tương tác đây là bài hát... đọc đoạn ngắn giới thiệu").
/// - Có nhạc từ app khác đang phát: iPhone cho app biết (AVAudioSession), không cần quyền, không nghe Micro.
/// - Tên bài: iPhone chỉ cho xem bài đang phát trong app Nhạc (Apple Music) và cần Sen cho phép một lần.
///   Spotify, YouTube, Zalo… không cho app khác đọc tên bài: Kitty chỉ nhún theo và nói chung chung.
struct PetSong: Equatable {
    var title: String
    var artist: String?
    var album: String?
    var genre: String?
    var year: Int?
    var key: String { [title, artist ?? ""].joined(separator: "|") }
}

@MainActor
enum PetMusic {
    static var otherAudioPlaying: Bool { AVAudioSession.sharedInstance().isOtherAudioPlaying }

    /// Bài đang phát trong app Nhạc; xin quyền một lần (lần đầu Kitty nghe thấy nhạc). nil nếu không biết.
    static func current() -> PetSong? {
        switch MPMediaLibrary.authorizationStatus() {
        case .authorized: break
        case .notDetermined:
            MPMediaLibrary.requestAuthorization { _ in }
            return nil
        default: return nil
        }
        guard let item = MPMusicPlayerController.systemMusicPlayer.nowPlayingItem,
              let title = item.title?.trimmingCharacters(in: .whitespacesAndNewlines), !title.isEmpty else { return nil }
        let year = item.releaseDate.map { Calendar.current.component(.year, from: $0) }
        return PetSong(title: title, artist: item.artist, album: item.albumTitle, genre: item.genre, year: year)
    }

    /// Đoạn giới thiệu ngắn (offline) từ thông tin bài hát có trên máy.
    static func intro(_ song: PetSong?, name: String) -> String {
        guard let song else {
            return ["Sen đang nghe nhạc hả? Nhạc vui ghê, \(name) nhún theo nè!",
                    "Có nhạc kìa! \(name) lắc lư một chút cho Sen xem nha."].randomElement()!
        }
        var line = "Sen đang nghe \"\(song.title)\""
        if let artist = song.artist, !artist.isEmpty { line += " của \(artist)" }
        line += " nè!"
        var details: [String] = []
        if let genre = song.genre, !genre.isEmpty { details.append("thể loại \(genre)") }
        if let album = song.album, !album.isEmpty, album != song.title { details.append("trong album \"\(album)\"") }
        if let year = song.year, year > 1900 { details.append("ra năm \(year)") }
        if !details.isEmpty { line += " Bài này " + details.joined(separator: ", ") + "." }
        return line + " \(name) nhún theo nha!"
    }
}
