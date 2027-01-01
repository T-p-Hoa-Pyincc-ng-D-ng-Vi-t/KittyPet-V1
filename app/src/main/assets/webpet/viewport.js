/* Old Android WebView may report a zero CSS layout viewport while innerHeight is valid. */
(function (root) {
  'use strict';
  var nativeWidth = 0, nativeHeight = 0;
  root.PetViewport = {
    setSize: function (width, height) {
      if (!isFinite(width) || !isFinite(height) || width<=0 || height<=0) return;
      nativeWidth = width; nativeHeight = height;
      var viewer = document.getElementById('pet');
      if (viewer) root.PetViewport.sync(viewer, document.body.classList.contains('preview'));
      root.dispatchEvent(new Event('resize'));
    },
    sync: function (viewer, preview) {
      var height = nativeHeight || Number(root.innerHeight);
      if (!isFinite(height) || height <= 0) return false;
      if (nativeWidth>0) {
        document.documentElement.style.width = nativeWidth + 'px';
        document.body.style.width = nativeWidth + 'px';
      }
      document.documentElement.style.height = height + 'px';
      document.body.style.height = height + 'px';
      // 28/12/2026: có phòng 3D thì Pet và phòng cao hết màn (room.js bù góc nhìn để Pet giữ cỡ và chỗ cũ).
      var body = document.body, room3d = !!(body && body.classList && body.classList.contains('room3d'));
      var full = preview || room3d;
      viewer.style.height = (full ? height : height * 0.70) + 'px';
      viewer.style.bottom = (full ? 0 : height * 0.05) + 'px';
      var room = typeof document.getElementById === 'function' ? document.getElementById('room') : null;
      if (room && room !== viewer) {room.style.height = height + 'px'; room.style.bottom = '0px';}
      return true;
    }
  };
})(window);
