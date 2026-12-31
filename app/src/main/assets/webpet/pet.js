(function () {
  'use strict';
  const viewer = document.getElementById('pet');
  // Pet nào thì do app chọn qua địa chỉ trang (#pet=<tên>); cả hai renderer đọc thuộc tính src.
  viewer.setAttribute('src', window.PetBoot.modelUrl);
  function sizeViewport() {window.PetViewport.sync(viewer, document.body.classList.contains('preview'));}
  sizeViewport();
  window.addEventListener('resize', sizeViewport);
  const player = new window.PetPlayback(viewer);
  let ready = false, latest = null, active = true, failed = false;
  // Skin = ảnh màu thay trên cùng mesh (không tải lại GLB). "original" là ảnh màu có sẵn trong model.glb.
  let skinShown = 'original', skinWanted = 'original', skinBusy = null, originalTexture = null;
  function skinName(value) {return /^[a-z0-9_]{1,32}$/.test(value || '') ? value : 'original';}
  async function setSkin(skin) {
    const url = skin === 'original' ? null : '../pets/' + window.PetBoot.petId + '/skins/' + skin + '.webp';
    if (typeof viewer.setSkinTexture === 'function') return viewer.setSkinTexture(url);
    const material = viewer.model && viewer.model.materials && viewer.model.materials[0];
    const slot = material && material.pbrMetallicRoughness.baseColorTexture;
    if (!slot) throw new Error('Pet không có ảnh màu để đổi skin.');
    if (!originalTexture) originalTexture = slot.texture;
    slot.setTexture(url ? await viewer.createTexture(url) : originalTexture);
  }
  function syncSkin() {
    if (!ready || failed || skinBusy || skinWanted === skinShown) return;
    const skin = skinWanted;
    skinBusy = setSkin(skin).then(() => {
      skinShown = skin; skinBusy = null;
      console.info('PetMetrics stage=skin_applied skin=' + skin);
      syncSkin();
    }, e => {skinBusy = null; fail('Không đổi được skin Pet: ' + e.message, 'load');});
  }
  // Đồ mặc 3D (iOS Demo 22/12/2026): món nằm sẵn trong GLB, vật liệu "Wear_<món>__<phần>" mặc định trong suốt (ẩn).
  // App gửi state.wear = ["bow.pink", "glasses", ...]; món có trong danh sách thì hiện. Pet không có món nào thì bỏ qua.
  // 28/12/2026 (chủ dự án: "store các vật phẩm nâng cao ưu tiên làm đẹp cho pet"): ".màu" tô phần "main" của món
  // (bảng màu trùng add_wearables.py và PetWear.swift); không có màu thì giữ màu gốc trong GLB.
  const WEAR_COLORS = {pink: [1.0, 0.42, 0.66], purple: [0.62, 0.45, 1.0], white: [0.97, 0.96, 0.95], gold: [1.0, 0.78, 0.28]};
  const wearBase = new Map();
  let wearShown = null, wearWanted = '';
  function wearList(value) {
    return (Array.isArray(value) ? value : []).filter(v => /^[a-z0-9]{1,24}(\.[a-z]{1,10})?$/.test(v)).sort().join(',');
  }
  function syncWear() {
    if (!ready || failed || wearWanted === wearShown) return;
    const materials = viewer.model && viewer.model.materials;
    if (!materials) return;
    const on = new Map((wearWanted ? wearWanted.split(',') : []).map(v => v.split('.')));
    let found = 0;
    for (const material of materials) {
      const match = /^Wear_([a-z0-9]+)__([a-z0-9_]+)/.exec(material.name || '');
      if (!match) continue;
      found++;
      const pbr = material.pbrMetallicRoughness, f = pbr.baseColorFactor;
      if (!wearBase.has(material.name)) wearBase.set(material.name, [f[0], f[1], f[2]]);
      const color = on.get(match[1]);
      const rgb = match[2].startsWith('main') && WEAR_COLORS[color] ? WEAR_COLORS[color] : wearBase.get(material.name);
      pbr.setBaseColorFactor([rgb[0], rgb[1], rgb[2], on.has(match[1]) ? 1 : 0]);
    }
    wearShown = wearWanted;
    console.info('PetMetrics stage=wear_applied wear=' + (wearWanted || 'none') + ' materials=' + found);
  }
  function milestone(stage) {
    console.info('PetMetrics stage=' + stage + ' elapsedMs=' +
      Math.round(performance.now() - window.PetBoot.startedAt) +
      ' renderer=' + window.PetBoot.renderer);
  }
  function native(name, value) {
    if (window.PetNative && typeof window.PetNative[name] === 'function') window.PetNative[name](value);
  }
  // kind: "renderer" (renderer không chạy được), "frame" (vẽ ra khung trống), "load" (đọc GLB/ảnh), "unknown".
  // App chỉ chuyển sang renderer tương thích với "renderer"/"frame" (Bước 6b).
  function fail(message, kind) {
    if (failed) return;
    failed = true; ready = false; if (typeof viewer.pause === 'function') viewer.pause();
    const el = document.getElementById('error'); el.hidden = false; el.textContent = message;
    native('failed', '[' + (kind || 'renderer') + '] ' + message);
  }
  // Bước 6b: mức đồ họa cao chỉ đổi cách vẽ (bóng mềm dưới chân Pet, nét theo màn hình, sáng hơn chút).
  function applyQuality() {
    const high = window.PetBoot.quality === 'high' && window.PetBoot.renderer === 'model-viewer-webgl2';
    if (high) {
      viewer.setAttribute('shadow-intensity', '0.55');
      viewer.setAttribute('shadow-softness', '0.9');
      viewer.setAttribute('exposure', '1.08');
      if (window.customElements) window.customElements.whenDefined('model-viewer').then(View => {
        try {View.minimumRenderScale = 1;} catch (e) {console.info('PetMetrics stage=quality_scale_skipped');}
      });
    }
    console.info('PetMetrics stage=quality quality=' + (high ? 'high' : 'standard') + ' renderer=' + window.PetBoot.renderer);
  }
  async function apply() {
    if (ready && latest && !failed) {
      await player.setActive(active);
      await player.apply(latest);
    }
  }
  window.PyinccPet = {
    receive: function (state) {
      latest = state;
      skinWanted = skinName(state.skin); syncSkin();
      wearWanted = wearList(state.wear); syncWear();
      document.body.classList.toggle('preview', !state.room);
      sizeViewport();
      viewer.cameraControls = !!state.inspect;
      apply().catch(e => fail(e.message, 'unknown'));
    },
    setActive: function (value) {active = !!value; if (ready) player.setActive(active).catch(e=>fail(e.message, 'unknown'));}
  };
  viewer.addEventListener('error', e => fail(e.detail && e.detail.message ? e.detail.message : 'Không tải được Pet 3D local. Kiểm tra WebView rồi thử lại.', 'load'));
  viewer.addEventListener('load', async () => {
    if (failed) return;
    milestone('glb_loaded');
    try {
      if (typeof viewer.appendAnimation !== 'function') throw new Error('WebView không hỗ trợ renderer Pet hiện tại.');
      ready = true; await apply(); syncSkin(); syncWear();
      requestAnimationFrame(() => requestAnimationFrame(() => {
        if (failed) return;
        try {
          const img = new Image();
          img.onload = () => {
            if (failed) return;
            try {
              const canvas=document.createElement('canvas');canvas.width=64;canvas.height=64;
              const ctx=canvas.getContext('2d');ctx.drawImage(img,0,0,64,64);
              const result=window.PetFrameCheck(ctx.getImageData(0,0,64,64).data,64,64,viewer.getBoundingClientRect());
              if (!result.visible) {fail('GLB đã tải nhưng khung hình Pet trống hoặc chỉ có vệt mỏng.', 'frame');return;}
              milestone('first_frame');
              native('ready', window.PetBoot.renderer);
            } catch (e) {fail('Không kiểm tra được khung hình Pet: '+e.message, 'frame');}
          };
          img.onerror=()=>fail('Không đọc được khung hình Pet sau render.', 'frame');
          img.src=viewer.toDataURL('image/png');
        } catch(e) {fail('Không kiểm tra được GPU Pet: '+e.message, 'frame');}
      }));
    } catch (e) {fail(e.message, 'renderer');}
  });
  // Tap on the mesh only. Drag, pinch and long press must not also trigger tap.
  const pointers = new Set(); let press = null, longTimer = null, gestureStartedAt = 0, gestureReported = false;
  viewer.addEventListener('camera-change', () => {
    if (gestureStartedAt && !gestureReported) {
      gestureReported = true;
      console.info('PetMetrics stage=camera_changed elapsedGestureMs=' + Math.round(performance.now() - gestureStartedAt));
    }
  });
  function clearLong() {if (longTimer) clearTimeout(longTimer); longTimer = null;}
  viewer.addEventListener('pointerdown', e => {
    pointers.add(e.pointerId);
    if (pointers.size === 2) {gestureStartedAt = performance.now(); gestureReported = false;}
    if (pointers.size !== 1 || !ready || !active) {clearLong(); if (press) press.moved=true; return;}
    const hit = viewer.positionAndNormalFromPoint(e.clientX, e.clientY);
    if (!hit) return;
    // Độ cao chỗ chạm trên Pet (0 = chân, 1 = đỉnh đầu) để app biết Sen chạm đầu, bụng hay chân (iOS Demo 22/12/2026).
    const at = hit.position && typeof hit.position.y === 'number' ? Math.max(0, Math.min(1.2, hit.position.y)) : -1;
    press = {id:e.pointerId,x:e.clientX,y:e.clientY,moved:false,long:false,at:at};
    longTimer = setTimeout(() => {
      if (press && !press.moved && active) {press.long=true; native('longPressed','');}
    }, 550);
  });
  viewer.addEventListener('pointermove', e => {
    if (press && Math.hypot(e.clientX-press.x,e.clientY-press.y)>10) {press.moved=true; clearLong();}
  });
  viewer.addEventListener('pointerup', e => {
    clearLong(); pointers.delete(e.pointerId);
    if (pointers.size === 0) gestureStartedAt = 0;
    if (press && press.id===e.pointerId) {
      if (!press.moved && !press.long && ready && active) native('tapped', press.at >= 0 ? press.at.toFixed(2) : '');
      press=null;
    }
  });
  viewer.addEventListener('pointercancel', e => {clearLong(); pointers.delete(e.pointerId); press=null; if (!pointers.size) gestureStartedAt=0;});
  document.addEventListener('visibilitychange', () => {
    if (document.hidden) {clearLong(); press=null; pointers.clear();}
    player.setActive(active && !document.hidden).catch(e=>fail(e.message, 'unknown'));
  });
  window.addEventListener('error', e => fail('Lỗi renderer local: '+e.message));
  window.addEventListener('unhandledrejection', e => fail('Lỗi renderer local: '+String(e.reason), 'unknown'));
  window.PetBoot.start();
  applyQuality();
})();
