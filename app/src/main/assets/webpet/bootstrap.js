/* ES5 boot runs before either renderer, including on older Android WebView. */
(function () {
  'use strict';
  var failed = false, started = false;
  function fail(message, kind) {
    if (failed) return;
    failed = true;
    // "[renderer]": lỗi của chính renderer (cú pháp JS, không tạo được WebGL). App chỉ chuyển sang renderer tương thích
    // với loại lỗi này; lỗi tạm thì thử lại đúng renderer một lần (Bước 6b, 21/12/2026).
    if (window.PetNative) window.PetNative.failed('[' + (kind || 'renderer') + '] ' + String(message));
  }
  window.PetBoot = {
    startedAt: performance.now(),
    mark: function (stage) {
      console.info('PetMetrics stage=' + stage + ' elapsedMs=' +
        Math.round(performance.now() - window.PetBoot.startedAt) +
        ' renderer=' + window.PetBoot.renderer);
    },
    moduleFailed: function () {fail('Không nạp được renderer Pet local.');},
    // Một bản app cho mọi Pet: phần sau dấu # là "cpu"/"compat" và "pet=<tên>", nối bằng "&".
    // Tên Pet chỉ gồm a-z, 0-9, _ ; mỗi Pet nằm ở ../pets/<tên>/model.glb.
    mode: '', petId: 'pet1', modelUrl: '../pets/pet1/model.glb',
    // "hq": máy mạnh, người dùng chưa tắt (Bước 6b). Chỉ renderer model-viewer dùng; renderer tương thích bỏ qua.
    quality: 'standard',
    start: function () {
      if (started || failed) return;
      started = true;
      var canvas = document.createElement('canvas'), gl = null, modern = false;
      try {gl = canvas.getContext('webgl2'); modern = !!gl;
        if (!gl) gl = canvas.getContext('webgl') || canvas.getContext('experimental-webgl');
      } catch (e) {fail('Không khởi tạo được WebGL: ' + e.message); return;}
      if (!gl) {fail('WebView không tạo được WebGL. Pet 3D chưa thể hiển thị trên dịch vụ WebView hiện tại.'); return;}
      var lose = gl.getExtension('WEBGL_lose_context'); if (lose) lose.loseContext();
      // 18/12/2026 (máy ảo Android 10, WebView 74): model-viewer 4.2 dùng cú pháp JS mới, WebView cũ báo lỗi cú pháp.
      // WebView dưới Chrome 90 dùng thẳng renderer tương thích, khỏi tốn một lần tải hỏng rồi mới chuyển.
      var ua = (typeof navigator !== 'undefined' && navigator.userAgent) || '';
      var chrome = /Chrome\/(\d+)/.exec(ua);
      if (chrome && Number(chrome[1]) < 90) modern = false;
      var mode = window.PetBoot.mode;
      window.PetBoot.cpuSkinning = mode === '#cpu';
      if (mode === '#compat' || window.PetBoot.cpuSkinning) modern = false;
      var script = document.createElement('script');
      if (modern) script.type = 'module';
      script.src = modern ? 'vendor/model-viewer-4.2.0.min.js' : 'vendor/compat-r152.min.js';
      script.onerror = window.PetBoot.moduleFailed;
      window.PetBoot.renderer = modern ? 'model-viewer-webgl2' : 'three-r152-webgl1';
      script.onload = function () {window.PetBoot.mark('renderer_loaded');};
      window.PetBoot.mark('renderer_requested');
      document.head.appendChild(script);
    }
  };
  (function () {
    var hash = window.location ? String(window.location.hash || '') : '';
    var parts = hash.replace(/^#/, '').split('&');
    for (var i = 0; i < parts.length; i++) {
      var part = parts[i], pet = /^pet=([a-z0-9_]{1,32})$/.exec(part);
      if (part === 'cpu' || part === 'compat') window.PetBoot.mode = '#' + part;
      else if (part === 'hq') window.PetBoot.quality = 'high';
      else if (pet) {window.PetBoot.petId = pet[1]; window.PetBoot.modelUrl = '../pets/' + pet[1] + '/model.glb';}
    }
  })();
  window.addEventListener('error', function (event) {
    if (event.message) fail('Renderer local: ' + event.message);
    else if (event.target && event.target.tagName === 'SCRIPT') window.PetBoot.moduleFailed();
  }, true);
  window.addEventListener('unhandledrejection', function (event) {fail('Renderer local: ' + String(event.reason), 'unknown');});
})();
