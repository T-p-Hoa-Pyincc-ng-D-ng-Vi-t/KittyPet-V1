import AVFoundation
import CallKit
import Speech
import SwiftUI

/// Giọng nói của Pet trên iPhone (22/12/2026): chỉ dùng phần có sẵn của iOS, miễn phí, không máy chủ riêng.
/// - Đọc: AVSpeechSynthesizer, chọn giọng tiếng Việt tốt nhất có trên máy (Cao cấp > Nâng cao > Mặc định).
/// - Nghe: SFSpeechRecognizer tiếng Việt, nghe trên máy khi iPhone hỗ trợ; máy chưa hỗ trợ thì iOS tự dùng dịch vụ nghe của Apple.
/// - Mic bận (đang gọi điện, gọi Zalo/Messenger) thì báo, không giành Mic.
@MainActor
final class PetVoice: NSObject, ObservableObject {
    @Published private(set) var speaking = false
    @Published private(set) var listening = false
    @Published private(set) var heard = ""

    var onSpeakingChanged: (@MainActor (Bool) -> Void)?

    private let synth = AVSpeechSynthesizer()
    private let callObserver = CXCallObserver()
    private let engine = AVAudioEngine()
    private var request: SFSpeechAudioBufferRecognitionRequest?
    private var task: SFSpeechRecognitionTask?
    private var silenceTimer: Timer?
    /// 24/12/2026, chủ dự án: "mic sẽ tắt sau 5 giây nếu không voice". Chưa nói hay nói xong rồi im 5 giây thì tắt Mic.
    nonisolated static let silenceSeconds: TimeInterval = 5
    /// Một lượt nghe dài nhất (giây), để câu dài không bị cắt.
    nonisolated static let maxTurnSeconds: TimeInterval = 30
    private var initialWait: TimeInterval = PetVoice.silenceSeconds
    private var maxTimer: Timer?
    private var finish: (@MainActor (String) -> Void)?

    override init() {
        super.init()
        synth.delegate = self
        NotificationCenter.default.addObserver(self, selector: #selector(interrupted(_:)),
                                               name: AVAudioSession.interruptionNotification, object: nil)
    }

    // MARK: - Đọc

    static var enabled: Bool { UserDefaults.standard.object(forKey: "voice_on") as? Bool ?? true }
    static var rate: Float { stored("voice_rate", 0.5) }
    static var pitch: Float { stored("voice_pitch", 1.22) }
    private static func stored(_ key: String, _ fallback: Float) -> Float {
        UserDefaults.standard.object(forKey: key) == nil ? fallback : Float(UserDefaults.standard.double(forKey: key))
    }
    static var voiceId: String { UserDefaults.standard.string(forKey: "voice_id") ?? "" }

    /// Các giọng tiếng Việt có trên máy, tốt nhất đứng đầu.
    static func vietnameseVoices() -> [AVSpeechSynthesisVoice] {
        AVSpeechSynthesisVoice.speechVoices()
            .filter { $0.language.hasPrefix("vi") }
            .sorted { $0.quality.rawValue > $1.quality.rawValue }
    }

    static func qualityName(_ voice: AVSpeechSynthesisVoice) -> String {
        if #available(iOS 16.0, *), voice.quality == .premium { return "Cao cấp" }
        return voice.quality == .enhanced ? "Nâng cao" : "Mặc định"
    }

    static func chosenVoice() -> AVSpeechSynthesisVoice? {
        let all = vietnameseVoices()
        return all.first { $0.identifier == voiceId } ?? all.first ?? AVSpeechSynthesisVoice(language: "vi-VN")
    }

    func speak(_ text: String) {
        guard Self.enabled, !listening else { return }
        let clean = text.replacingOccurrences(of: "…", with: ", ").trimmingCharacters(in: .whitespacesAndNewlines)
        guard !clean.isEmpty else { return }
        if synth.isSpeaking { synth.stopSpeaking(at: .immediate) }
        let session = AVAudioSession.sharedInstance()
        try? session.setCategory(.playback, mode: .spokenAudio, options: [.duckOthers])
        try? session.setActive(true)
        let utterance = AVSpeechUtterance(string: clean)
        utterance.voice = Self.chosenVoice()
        // Giọng mèo: cao hơn và chậm hơn chút cho rõ chữ, ngắt nhẹ trước câu nói.
        utterance.rate = Self.rate
        utterance.pitchMultiplier = Self.pitch
        utterance.preUtteranceDelay = 0.05
        utterance.postUtteranceDelay = 0.1
        synth.speak(utterance)
    }

    func stopSpeaking() {
        if synth.isSpeaking { synth.stopSpeaking(at: .immediate) }
        setSpeaking(false)
    }

    private func setSpeaking(_ value: Bool) {
        guard speaking != value else { return }
        speaking = value
        onSpeakingChanged?(value)
        if !value && !listening {
            try? AVAudioSession.sharedInstance().setActive(false, options: [.notifyOthersOnDeactivation])
        }
    }

    // MARK: - Nghe

    /// Có nghe được hoàn toàn trên máy không (để hiện ở Cài đặt).
    static var onDeviceListening: String {
        guard let recognizer = SFSpeechRecognizer(locale: Locale(identifier: "vi-VN")) else { return "Máy chưa có tiếng Việt" }
        return recognizer.supportsOnDeviceRecognition ? "Nghe trên máy, không cần mạng" : "Nghe qua dịch vụ có sẵn của Apple (cần mạng)"
    }

    /// Chưa từng hỏi quyền Mic hay quyền nghe giọng: cần giải thích trước khi iPhone hỏi (hợp đồng âm thanh 25/10/2026).
    var needsPermissionPrompt: Bool {
        SFSpeechRecognizer.authorizationStatus() == .notDetermined
            || AVAudioSession.sharedInstance().recordPermission == .undetermined
    }

    var callActive: Bool { callObserver.calls.contains { !$0.hasEnded } }

    /// Bắt đầu nghe. Xong (im lặng 5 giây, hết 30 giây hoặc bấm lại nút) thì gọi `done` với câu nghe được.
    /// Lỗi thì gọi `failed` với lời báo dễ hiểu.
    func startListening(initialWait: TimeInterval = PetVoice.silenceSeconds, done: @escaping @MainActor (String) -> Void, failed: @escaping @MainActor (String) -> Void) {
        guard !listening else { stopListening(); return }
        self.initialWait = initialWait
        if callActive { failed("Mic đang được cuộc gọi dùng. Gọi xong Sen bấm Mic lại nhé, hoặc nhắn chữ cho tớ."); return }
        stopSpeaking()
        SFSpeechRecognizer.requestAuthorization { status in
            Task { @MainActor in
                guard status == .authorized else {
                    failed("Sen cho phép Nhận dạng giọng nói trong Cài đặt iPhone để tớ nghe được nhé."); return
                }
                AVAudioSession.sharedInstance().requestRecordPermission { granted in
                    Task { @MainActor in
                        guard granted else { failed("Sen cho phép Micro trong Cài đặt iPhone để tớ nghe được nhé."); return }
                        self.beginRecognition(done: done, failed: failed)
                    }
                }
            }
        }
    }

    private func beginRecognition(done: @escaping @MainActor (String) -> Void, failed: @escaping @MainActor (String) -> Void) {
        guard let recognizer = SFSpeechRecognizer(locale: Locale(identifier: "vi-VN")) else {
            failed("iPhone này chưa nghe được tiếng Việt. Sen nhắn chữ cho tớ nha."); return
        }
        guard recognizer.isAvailable else {
            failed("Lúc này máy chưa nghe được tiếng Việt (có thể do mất mạng). Sen nhắn chữ cho tớ nha."); return
        }
        let session = AVAudioSession.sharedInstance()
        do {
            try session.setCategory(.record, mode: .measurement, options: [.duckOthers])
            try session.setActive(true, options: .notifyOthersOnDeactivation)
        } catch {
            failed("Mic đang bận với app khác. Sen thử lại sau hoặc nhắn chữ cho tớ nhé."); return
        }
        let request = SFSpeechAudioBufferRecognitionRequest()
        request.shouldReportPartialResults = true
        // Ưu tiên offline: máy hỗ trợ nghe trên máy thì bắt buộc nghe trên máy.
        if recognizer.supportsOnDeviceRecognition { request.requiresOnDeviceRecognition = true }
        if #available(iOS 16.0, *) { request.addsPunctuation = true }
        self.request = request
        finish = done
        heard = ""
        let input = engine.inputNode
        let format = input.outputFormat(forBus: 0)
        guard format.sampleRate > 0 else {
            failed("Mic đang bận với app khác. Sen thử lại sau hoặc nhắn chữ cho tớ nhé."); cleanup(); return
        }
        input.removeTap(onBus: 0)
        input.installTap(onBus: 0, bufferSize: 1024, format: format) { [weak request] buffer, _ in
            request?.append(buffer)
        }
        engine.prepare()
        do { try engine.start() } catch {
            failed("Không mở được Mic. Sen thử lại hoặc nhắn chữ cho tớ nhé."); cleanup(); return
        }
        listening = true
        task = recognizer.recognitionTask(with: request) { [weak self] result, error in
            Task { @MainActor in
                guard let self else { return }
                if let result {
                    self.heard = result.bestTranscription.formattedString
                    self.armSilence()
                    if result.isFinal { self.complete() }
                } else if error != nil, self.listening {
                    self.complete()
                }
            }
        }
        maxTimer = Timer.scheduledTimer(withTimeInterval: Self.maxTurnSeconds, repeats: false) { [weak self] _ in
            Task { @MainActor in self?.stopListening() }
        }
        armSilence(initial: true)
    }

    private func armSilence(initial: Bool = false) {
        silenceTimer?.invalidate()
        silenceTimer = Timer.scheduledTimer(withTimeInterval: initial ? initialWait : Self.silenceSeconds, repeats: false) { [weak self] _ in
            Task { @MainActor in self?.stopListening() }
        }
    }

    /// Dừng nghe và gửi câu đã nghe được.
    func stopListening() {
        guard listening else { return }
        request?.endAudio()
        // Đợi kết quả cuối trong chốc lát; không có thì dùng câu đang có.
        Task { @MainActor [weak self] in
            try? await Task.sleep(nanoseconds: 600_000_000)
            self?.complete()
        }
    }

    private func complete() {
        guard listening else { return }
        let text = heard.trimmingCharacters(in: .whitespacesAndNewlines)
        let callback = finish
        cleanup()
        callback?(text)
    }

    private func cleanup() {
        silenceTimer?.invalidate(); maxTimer?.invalidate()
        silenceTimer = nil; maxTimer = nil
        if engine.isRunning { engine.stop() }
        engine.inputNode.removeTap(onBus: 0)
        task?.cancel(); task = nil
        request = nil
        finish = nil
        listening = false
        try? AVAudioSession.sharedInstance().setActive(false, options: [.notifyOthersOnDeactivation])
    }

    /// Bỏ lượt nghe đang chạy, không gửi câu đã nghe (Kitty ngủ, rời app).
    func cancelListening() {
        if listening { finish = nil; cleanup() }
    }

    /// App ẩn hoặc tắt màn hình: dừng nói và tắt Mic (không chạy ngầm).
    func stopAll() {
        stopSpeaking()
        if listening { finish = nil; cleanup() }
    }

    @objc nonisolated private func interrupted(_ note: Notification) {
        Task { @MainActor in self.stopAll() }
    }
}

extension PetVoice: AVSpeechSynthesizerDelegate {
    nonisolated func speechSynthesizer(_ synthesizer: AVSpeechSynthesizer, didStart utterance: AVSpeechUtterance) {
        Task { @MainActor in self.setSpeaking(true) }
    }
    nonisolated func speechSynthesizer(_ synthesizer: AVSpeechSynthesizer, didFinish utterance: AVSpeechUtterance) {
        Task { @MainActor in if !self.synth.isSpeaking { self.setSpeaking(false) } }
    }
    nonisolated func speechSynthesizer(_ synthesizer: AVSpeechSynthesizer, didCancel utterance: AVSpeechUtterance) {
        Task { @MainActor in if !self.synth.isSpeaking { self.setSpeaking(false) } }
    }
}
