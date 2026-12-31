import SwiftUI
import UniformTypeIdentifiers
import WebKit

/// Cầu nối tới trang 3D dùng chung với Android (webpet). Trang được nạp qua scheme riêng "kittypet://"
/// để model-viewer đọc được pets/<tên>/model.glb (file:// không cho fetch).
@MainActor
protocol PetWebBridge: AnyObject {
    func send(_ state: [String: Any])
    /// Dừng/chạy lại vẽ (app ẩn thì dừng, không chạy ngầm).
    func setActive(_ value: Bool)
    func run(_ script: String)
    /// Outhome (22/12/2026): chụp vùng Pet đứng trên thảm (ảnh vuông) để ghép cửa sổ nổi Picture in Picture.
    func snapshotPet() async -> UIImage?
}

/// Trả file trong app bundle cho scheme kittypet://pet/<đường dẫn>.
/// iOS Demo 22/12/2026 (Pet mượt hơn): đọc file ở luồng nền (không chặn giao diện khi nạp GLB 3-5 MB),
/// giữ bản đã đọc trong bộ nhớ đệm nên đổi Pet / đổi chất lượng / trang 3D nạp lại gần như tức thì.
enum BundleFiles {
    private static let cache: NSCache<NSString, NSData> = {
        let c = NSCache<NSString, NSData>(); c.totalCostLimit = 48 * 1024 * 1024; return c
    }()
    static let queue = DispatchQueue(label: "kittypet.files", qos: .userInitiated, attributes: .concurrent)

    /// Đọc file trong bundle (chỉ trong thư mục app), có bộ nhớ đệm. Gọi ở luồng nền.
    static func load(_ file: URL, root: URL) -> Data? {
        guard file.path.hasPrefix(root.standardizedFileURL.path) else { return nil }
        let key = file.path as NSString
        if let hit = cache.object(forKey: key) { return hit as Data }
        guard let data = try? Data(contentsOf: file, options: .mappedIfSafe) else { return nil }
        cache.setObject(data as NSData, forKey: key, cost: data.count)
        return data
    }
}

@MainActor
final class BundleSchemeHandler: NSObject, WKURLSchemeHandler {
    static let scheme = "kittypet"
    /// Yêu cầu WebKit đã hủy: không được trả dữ liệu cho chúng nữa (trả sẽ làm app văng).
    private var stopped = Set<ObjectIdentifier>()

    func webView(_ webView: WKWebView, start task: WKURLSchemeTask) {
        guard let url = task.request.url, let root = Bundle.main.resourceURL else {
            task.didFailWithError(URLError(.badURL)); return
        }
        let relative = url.path.hasPrefix("/") ? String(url.path.dropFirst()) : url.path
        let file = root.appendingPathComponent(relative).standardizedFileURL
        let id = ObjectIdentifier(task)
        stopped.remove(id)
        BundleFiles.queue.async {
            let data = BundleFiles.load(file, root: root)
            Task { @MainActor [weak self] in
                self?.finish(task, id: id, url: url, ext: file.pathExtension, data: data)
            }
        }
    }

    private func finish(_ task: WKURLSchemeTask, id: ObjectIdentifier, url: URL, ext: String, data: Data?) {
        guard !stopped.contains(id) else { stopped.remove(id); return }
        guard let data else {
            task.didReceive(HTTPURLResponse(url: url, statusCode: 404, httpVersion: "HTTP/1.1", headerFields: nil)!)
            task.didFinish(); return
        }
        let response = HTTPURLResponse(url: url, statusCode: 200, httpVersion: "HTTP/1.1",
                                       headerFields: ["Content-Type": Self.mime(for: ext), "Content-Length": String(data.count)])!
        task.didReceive(response)
        task.didReceive(data)
        task.didFinish()
    }

    func webView(_ webView: WKWebView, stop task: WKURLSchemeTask) { stopped.insert(ObjectIdentifier(task)) }

    nonisolated static func mime(for ext: String) -> String {
        switch ext.lowercased() {
        case "html": return "text/html; charset=utf-8"
        case "js", "mjs": return "text/javascript; charset=utf-8"
        case "css": return "text/css; charset=utf-8"
        case "glb": return "model/gltf-binary"
        case "png": return "image/png"
        case "webp": return "image/webp"
        case "json": return "application/json"
        case "wasm": return "application/wasm"
        default: return UTType(filenameExtension: ext)?.preferredMIMEType ?? "application/octet-stream"
        }
    }
}

struct PetWebView: UIViewRepresentable {
    @ObservedObject var controller: PetController
    /// Tên thư mục Pet trong pets/ (dùng chung với Android).
    var petId: String = "pet1"
    /// Đồ họa đẹp (bóng mềm, nét theo màn hình): iPhone 16 Pro mặc định bật, tắt được trong Cài đặt.
    var highQuality: Bool = true

    func makeCoordinator() -> Coordinator { Coordinator(controller: controller) }

    func makeUIView(context: Context) -> WKWebView {
        let config = WKWebViewConfiguration()
        config.setURLSchemeHandler(BundleSchemeHandler(), forURLScheme: BundleSchemeHandler.scheme)
        let content = WKUserContentController()
        // Bản Android gọi window.PetNative.ready/failed/tapped/longPressed; ở iPhone chuyển sang messageHandlers.
        let shim = """
        (function () {
          var info = console.info;
          console.info = function () {
            try { window.webkit.messageHandlers.pet.postMessage({kind: 'log', value: Array.prototype.join.call(arguments, ' ')}); } catch (e) {}
            return info.apply(console, arguments);
          };
        })();
        window.PetNative = {
          ready: function (v) { window.webkit.messageHandlers.pet.postMessage({kind: 'ready', value: String(v)}); },
          failed: function (v) { window.webkit.messageHandlers.pet.postMessage({kind: 'failed', value: String(v)}); },
          tapped: function (v) { window.webkit.messageHandlers.pet.postMessage({kind: 'tapped', value: String(v || '')}); },
          longPressed: function (v) { window.webkit.messageHandlers.pet.postMessage({kind: 'longPressed', value: ''}); }
        };
        """
        content.addUserScript(WKUserScript(source: shim, injectionTime: .atDocumentStart, forMainFrameOnly: true))
        // Pet mượt hơn (22/12/2026): iPhone màn 3x vẽ 3D ở 2x là đủ nét, giảm ~55% điểm ảnh phải vẽ mỗi khung hình;
        // chuyển động nối mềm hơn (260 ms thay 160 ms). Chỉ áp cho bản iPhone, không đổi trang 3D dùng chung.
        let smooth = """
        (function () {
          var real = window.devicePixelRatio || 1;
          try { Object.defineProperty(window, 'devicePixelRatio', {get: function () { return Math.min(2, real); }, configurable: true}); } catch (e) {}
          document.addEventListener('DOMContentLoaded', function () {
            var v = document.getElementById('pet');
            if (v) v.setAttribute('animation-crossfade-duration', '260');
          });
        })();
        """
        content.addUserScript(WKUserScript(source: smooth, injectionTime: .atDocumentStart, forMainFrameOnly: true))
        content.add(context.coordinator, name: "pet")
        config.userContentController = content
        config.allowsInlineMediaPlayback = true
        let web = WKWebView(frame: .zero, configuration: config)
        web.isOpaque = false
        web.backgroundColor = .clear
        web.scrollView.backgroundColor = .clear
        web.scrollView.isScrollEnabled = false
        web.scrollView.contentInsetAdjustmentBehavior = .never
        web.navigationDelegate = context.coordinator
        if #available(iOS 16.4, *) { web.isInspectable = true }
        context.coordinator.web = web
        controller.web = context.coordinator
        let safe = petId.range(of: "^[a-z0-9_]{1,32}$", options: .regularExpression) != nil ? petId : "pet1"
        let hash = "pet=\(safe)" + (highQuality ? "&hq" : "")
        web.load(URLRequest(url: URL(string: "\(BundleSchemeHandler.scheme)://pet/webpet/index.html#\(hash)")!))
        return web
    }

    func updateUIView(_ web: WKWebView, context: Context) {}

    @MainActor
    final class Coordinator: NSObject, WKScriptMessageHandler, WKNavigationDelegate, PetWebBridge {
        let controller: PetController
        weak var web: WKWebView?
        init(controller: PetController) { self.controller = controller }

        func userContentController(_ userContentController: WKUserContentController, didReceive message: WKScriptMessage) {
            guard let body = message.body as? [String: Any], let kind = body["kind"] as? String else { return }
            NSLog("KittyPetBridge kind=%@ value=%@", kind, (body["value"] as? String) ?? "")
            switch kind {
            case "ready": controller.onReady()
            // Trang 3D gửi "[loại] lời báo" (Bước 6b); iPhone chỉ hiện lời báo.
            case "failed": controller.onFailure(((body["value"] as? String) ?? "Không tải được Pet 3D")
                .replacingOccurrences(of: "^\\[[a-z]+\\] ", with: "", options: .regularExpression))
            case "tapped": controller.tapped(at: Double((body["value"] as? String) ?? ""))
            case "longPressed": controller.longPressed()
            default: break
            }
        }

        func webView(_ webView: WKWebView, didFinish navigation: WKNavigation!) {
            let size = webView.bounds.size
            webView.evaluateJavaScript("window.PetViewport && window.PetViewport.setSize(\(size.width),\(size.height))")
        }

        func setActive(_ value: Bool) {
            web?.evaluateJavaScript("window.PyinccPet && window.PyinccPet.setActive(\(value ? "true" : "false"))")
        }

        func run(_ script: String) { web?.evaluateJavaScript(script) }

        /// Pet đứng trên thảm ở 88% chiều cao khung (giống Android RUG_Y); chụp vuông quanh Pet, rộng hơn Pet một chút.
        func snapshotPet() async -> UIImage? {
            guard let web, web.bounds.width > 0, web.bounds.height > 0 else { return nil }
            let bounds = web.bounds
            let side = min(bounds.width, bounds.height * 0.34)
            let centerY = min(bounds.height - side / 2, bounds.height * 0.75)
            let config = WKSnapshotConfiguration()
            config.rect = CGRect(x: bounds.midX - side / 2, y: centerY - side / 2, width: side, height: side)
            config.snapshotWidth = 360
            config.afterScreenUpdates = false
            return await withCheckedContinuation { continuation in
                web.takeSnapshot(with: config) { image, _ in continuation.resume(returning: image) }
            }
        }

        func send(_ state: [String: Any]) {
            guard let web, let data = try? JSONSerialization.data(withJSONObject: state),
                  let json = String(data: data, encoding: .utf8) else { return }
            web.evaluateJavaScript("window.PyinccPet && window.PyinccPet.receive(\(json))")
        }
    }
}
