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
      viewer.style.height = (preview ? height : height * 0.70) + 'px';
      viewer.style.bottom = (preview ? 0 : height * 0.05) + 'px';
      return true;
    }
  };
})(window);
