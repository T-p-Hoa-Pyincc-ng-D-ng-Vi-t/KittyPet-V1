import Foundation
#if canImport(LlamaSwift)
import LlamaSwift
#endif

/// Bộ não AI mã nguồn mở chạy ngay trên iPhone (23/12/2026, chủ dự án: "AI module nhẹ nhất source mở tích hợp để dùng
/// offline và online").
///
/// - Bộ chạy: llama.cpp (MIT) qua gói Swift llama.swift (MIT), chạy trên máy, không máy chủ, không key, không phí.
/// - Mô hình: Qwen2.5-0.5B-Instruct (Apache 2.0, có tiếng Việt), bản nén q4_0 khoảng 430 MB: nhỏ nhất trong các mô hình
///   mở còn trả lời tiếng Việt được. Không nằm sẵn trong app (app nhẹ); Sen bấm tải một lần trong Cài đặt (nên dùng Wi‑Fi),
///   sau đó dùng được cả khi tắt mạng. Có mạng mà Kitty vẫn chưa biết thì mới hỏi Gemini (nếu Sen bật).
/// - Chỉ chạy khi Sen nói chuyện với Kitty (app đang mở), trả lời ngắn (tối đa 80 token), nạp mô hình một lần rồi giữ.
@MainActor
final class PetLocalLLM: ObservableObject {
    enum State: Equatable {
        case notDownloaded
        case downloading(Double)
        case ready
        case failed(String)
    }

    static let shared = PetLocalLLM()
    static let enabledKey = "local_llm_on"
    static let modelName = "Qwen2.5-0.5B-Instruct (q4_0)"
    nonisolated static let modelFile = "qwen2.5-0.5b-instruct-q4_0.gguf"
    /// Kho chính thức của Qwen trên Hugging Face (Apache 2.0).
    static let modelURL = URL(string: "https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF/resolve/main/qwen2.5-0.5b-instruct-q4_0.gguf")!
    static let approxMB = 430

    @Published private(set) var state: State = .notDownloaded

    private var download: URLSessionDownloadTask?
    private var progressWatch: NSKeyValueObservation?
    private let engine = LlamaEngine()

    static var available: Bool {
        #if canImport(LlamaSwift)
        return true
        #else
        return false
        #endif
    }

    var enabled: Bool { UserDefaults.standard.object(forKey: Self.enabledKey) as? Bool ?? true }

    var modelPath: URL {
        let base = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first
            ?? FileManager.default.temporaryDirectory
        return base.appendingPathComponent("models", isDirectory: true).appendingPathComponent(Self.modelFile)
    }

    init() {
        state = Self.looksValid(modelPath) ? .ready : .notDownloaded
    }

    var statusText: String {
        if !Self.available { return "Bản build này chưa có bộ chạy llama.cpp" }
        switch state {
        case .notDownloaded: return "Chưa tải (khoảng \(Self.approxMB) MB)"
        case .downloading(let p): return "Đang tải \(Int(p * 100))%"
        case .ready: return enabled ? "Sẵn sàng, chạy trên máy" : "Đã tải, đang tắt"
        case .failed(let m): return "Lỗi: \(m)"
        }
    }

    // MARK: Tải và xoá mô hình

    func startDownload() {
        if case .downloading = state { return }
        state = .downloading(0)
        NSLog("KittyPetBridge localllm download=start")
        let task = URLSession.shared.downloadTask(with: Self.modelURL) { [weak self] temp, response, error in
            // Chuyển file ngay trong hàm này (file tạm bị xoá khi hàm trả về).
            var problem: String?
            if let error { problem = error.localizedDescription }
            else if let http = response as? HTTPURLResponse, http.statusCode != 200 { problem = "máy chủ trả mã \(http.statusCode)" }
            else if let temp {
                let target = PetLocalLLM.modelPathNonisolated()
                try? FileManager.default.createDirectory(at: target.deletingLastPathComponent(), withIntermediateDirectories: true)
                try? FileManager.default.removeItem(at: target)
                do {
                    try FileManager.default.moveItem(at: temp, to: target)
                    var url = target
                    var values = URLResourceValues()
                    values.isExcludedFromBackup = true
                    try? url.setResourceValues(values)
                    if !PetLocalLLM.looksValid(target) { problem = "file tải về không đúng"; try? FileManager.default.removeItem(at: target) }
                } catch { problem = error.localizedDescription }
            } else { problem = "không có file" }
            Task { @MainActor in
                guard let self else { return }
                self.progressWatch = nil
                self.download = nil
                self.state = problem.map { State.failed($0) } ?? .ready
                NSLog("KittyPetBridge localllm download=%@", problem ?? "done")
            }
        }
        progressWatch = task.progress.observe(\.fractionCompleted, options: [.new]) { [weak self] progress, _ in
            let value = progress.fractionCompleted
            Task { @MainActor in
                guard let self, case .downloading = self.state else { return }
                self.state = .downloading(value)
            }
        }
        download = task
        task.resume()
    }

    func cancelDownload() {
        download?.cancel()
        download = nil
        progressWatch = nil
        state = Self.looksValid(modelPath) ? .ready : .notDownloaded
    }

    func deleteModel() {
        cancelDownload()
        Task { await engine.unload() }
        try? FileManager.default.removeItem(at: modelPath)
        state = .notDownloaded
    }

    // MARK: Trả lời

    /// Câu trả lời ngắn bằng tiếng Việt, hoặc nil nếu chưa tải, đang tắt, bản build thiếu bộ chạy hay quá 15 giây.
    func answer(_ text: String, name: String, memory: String) async -> String? {
        guard Self.available, enabled, state == .ready else { return nil }
        var system = "Bạn là \(name), chú mèo cưng 3D dễ thương sống trong điện thoại của Sen. "
            + "Luôn trả lời bằng tiếng Việt, tối đa hai câu ngắn, giọng vui vẻ, xưng là tớ và gọi người dùng là Sen. "
            + "Không bịa số liệu; không biết thì nói thật."
        if !memory.isEmpty { system += " Điều \(name) biết về Sen: \(memory)." }
        // 23/12/2026: gọi chủ đúng cách chủ chọn, kèm giới tính và tuổi nếu chủ đã nói.
        system = PetAddress.apply(system) + " " + PetAddress.promptNote
        let prompt = "<|im_start|>system\n\(system)<|im_end|>\n<|im_start|>user\n\(text)<|im_end|>\n<|im_start|>assistant\n"
        let path = modelPath.path
        let engine = self.engine
        let started = Date()
        let raw = await withTaskGroup(of: String?.self) { group -> String? in
            group.addTask { await engine.generate(modelPath: path, prompt: prompt, maxTokens: 80) }
            group.addTask { try? await Task.sleep(nanoseconds: 15_000_000_000); return nil }
            let first = await group.next() ?? nil
            group.cancelAll()
            return first
        }
        let reply = Self.tidy(raw ?? "")
        NSLog("KittyPetBridge localllm answered=%@ ms=%d", reply.isEmpty ? "no" : "yes", Int(Date().timeIntervalSince(started) * 1000))
        return reply.isEmpty ? nil : reply
    }

    /// Bỏ phần thừa: thẻ hội thoại, xuống dòng, giữ tối đa hai câu.
    nonisolated static func tidy(_ text: String) -> String {
        var t = text
        for tag in ["<|im_end|>", "<|im_start|>", "<|endoftext|>"] { t = t.components(separatedBy: tag).first ?? t }
        t = t.replacingOccurrences(of: "\n", with: " ").trimmingCharacters(in: .whitespacesAndNewlines)
        var sentences: [String] = []
        var current = ""
        for ch in t {
            current.append(ch)
            if ".!?…".contains(ch) { sentences.append(current); current = "" ; if sentences.count == 2 { break } }
        }
        if sentences.count < 2, !current.trimmingCharacters(in: .whitespaces).isEmpty, sentences.isEmpty { sentences.append(current) }
        return sentences.joined().trimmingCharacters(in: .whitespaces)
    }

    nonisolated static func looksValid(_ url: URL) -> Bool {
        guard let attrs = try? FileManager.default.attributesOfItem(atPath: url.path),
              let size = attrs[.size] as? NSNumber, size.int64Value > 200_000_000,
              let handle = try? FileHandle(forReadingFrom: url) else { return false }
        defer { try? handle.close() }
        let magic = (try? handle.read(upToCount: 4)) ?? Data()
        return magic == Data("GGUF".utf8)
    }

    nonisolated static func modelPathNonisolated() -> URL {
        let base = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first
            ?? FileManager.default.temporaryDirectory
        return base.appendingPathComponent("models", isDirectory: true).appendingPathComponent(modelFile)
    }
}

/// Chạy llama.cpp ở luồng riêng (actor), nạp mô hình một lần, mỗi câu tạo ngữ cảnh mới (đơn giản, không lẫn câu trước).
actor LlamaEngine {
    #if canImport(LlamaSwift)
    private var model: OpaquePointer?
    private var loadedPath: String?
    private var backendReady = false
    #endif

    func unload() {
        #if canImport(LlamaSwift)
        if let model { llama_model_free(model) }
        model = nil
        loadedPath = nil
        #endif
    }

    func generate(modelPath: String, prompt: String, maxTokens: Int) -> String? {
        #if canImport(LlamaSwift)
        if !backendReady { llama_backend_init(); backendReady = true }
        if model == nil || loadedPath != modelPath {
            unload()
            var params = llama_model_default_params()
            #if targetEnvironment(simulator)
            params.n_gpu_layers = 0          // máy ảo không có Metal đủ cho llama.cpp
            #else
            params.n_gpu_layers = 99
            #endif
            guard let loaded = llama_model_load_from_file(modelPath, params) else { return nil }
            model = loaded
            loadedPath = modelPath
        }
        guard let model else { return nil }
        var ctxParams = llama_context_default_params()
        ctxParams.n_ctx = 1024
        ctxParams.n_batch = 512
        guard let ctx = llama_init_from_model(model, ctxParams) else { return nil }
        defer { llama_free(ctx) }
        let vocab = llama_model_get_vocab(model)

        let utf8Count = Int32(prompt.utf8.count)
        var tokens = [llama_token](repeating: 0, count: Int(utf8Count) + 8)
        let count = llama_tokenize(vocab, prompt, utf8Count, &tokens, Int32(tokens.count), true, true)
        guard count > 0, count < 900 else { return nil }
        tokens = Array(tokens.prefix(Int(count)))

        let sparams = llama_sampler_chain_default_params()
        guard let sampler = llama_sampler_chain_init(sparams) else { return nil }
        defer { llama_sampler_free(sampler) }
        llama_sampler_chain_add(sampler, llama_sampler_init_top_k(40))
        llama_sampler_chain_add(sampler, llama_sampler_init_top_p(0.9, 1))
        llama_sampler_chain_add(sampler, llama_sampler_init_temp(0.7))
        llama_sampler_chain_add(sampler, llama_sampler_init_dist(UInt32.random(in: 1...UInt32.max)))

        var bytes: [UInt8] = []
        let ok = tokens.withUnsafeMutableBufferPointer { buffer -> Bool in
            llama_decode(ctx, llama_batch_get_one(buffer.baseAddress, Int32(buffer.count))) == 0
        }
        guard ok else { return nil }
        for _ in 0..<maxTokens {
            if Task.isCancelled { break }
            var next = llama_sampler_sample(sampler, ctx, -1)
            if llama_vocab_is_eog(vocab, next) { break }
            var piece = [CChar](repeating: 0, count: 64)
            let n = llama_token_to_piece(vocab, next, &piece, Int32(piece.count), 0, false)
            if n > 0 { bytes.append(contentsOf: piece.prefix(Int(n)).map { UInt8(bitPattern: $0) }) }
            let stepOK = withUnsafeMutablePointer(to: &next) { pointer in
                llama_decode(ctx, llama_batch_get_one(pointer, 1)) == 0
            }
            if !stepOK { break }
        }
        return String(decoding: bytes, as: UTF8.self)
        #else
        return nil
        #endif
    }
}
