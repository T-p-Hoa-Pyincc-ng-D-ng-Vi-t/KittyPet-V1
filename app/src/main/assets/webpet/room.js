/* Phòng Home 3D (28/12/2026, chủ dự án: "tạo một không gian Home đẹp nhe 3D có thể gắn các phụ kiện").
 *
 * Phòng là một GLB riêng (../rooms/room.glb), ánh sáng bake sẵn vào ảnh (vật liệu không nhận đèn).
 * - model-viewer: phòng là thẻ <model-viewer id="room"> nằm sau Pet, không nhận chạm, đi theo đúng góc nhìn của Pet
 *   mỗi khi Pet xoay hoặc zoom. Hai thẻ dùng chung một bộ vẽ WebGL của model-viewer.
 * - Renderer tương thích (WebView cũ): phòng nạp vào cùng cảnh với Pet (viewer.setRoom).
 * Phụ kiện: vật liệu "Decor_<id>__body" (MASK) và "Decor_<id>__shadow" (bóng mềm), ẩn/hiện bằng alpha như đồ mặc Pet.
 * Màu phòng: thay ảnh của vật liệu "Room_shell" bằng ../rooms/room_<màu>.jpg; ảnh mặc định trong GLB là "kitty".
 * Phòng lỗi thì chỉ ẩn phòng 3D (ảnh phòng 2D của app vẫn ở phía dưới), không báo Pet lỗi.
 */
(function (root) {
  'use strict';
  const THEMES = ['kitty', 'lavender', 'pink'];
  const DEFAULT_THEME = 'kitty';
  const ROOM_URL = '../rooms/room.glb';
  // Góc nhìn khi có phòng 3D: thẻ Pet cao cả màn thay vì 70%, nên mở rộng góc nhìn và nâng điểm nhìn
  // để Pet vẫn to như cũ và đứng đúng chỗ cũ (giữa thảm, 40% chiều cao tính từ đáy).
  const ROOM_VIEW = {fov: 44.5, target: '0m 0.68m 0m', maxOrbit: 'auto 95deg 4.3m'};

  function themeName(value) {return THEMES.indexOf(value) >= 0 ? value : DEFAULT_THEME;}
  function decorKey(value) {
    return (Array.isArray(value) ? value : []).filter(v => /^[a-z_]{1,24}$/.test(v)).sort().join(',');
  }
  /** Độ trong suốt cho từng vật liệu phụ kiện: 1 = hiện, 0 = ẩn. Vật liệu khác thì null (không đụng). */
  function decorAlpha(materialName, shown) {
    const match = /^Decor_([a-z_]+)__(body|shadow)$/.exec(materialName || '');
    if (!match) return null;
    return shown.has(match[1]) ? 1 : 0;
  }
  /** Góc nhìn đặt vào model-viewer để góc thật (đã bị model-viewer nới theo khung) bằng góc mong muốn. */
  function compensatedFov(wantedDeg, setDeg, actualDeg) {
    const rad = Math.PI / 180;
    const k = Math.tan(actualDeg * rad / 2) / Math.tan(setDeg * rad / 2);
    if (!isFinite(k) || k <= 0) return wantedDeg;
    return 2 * Math.atan(Math.tan(wantedDeg * rad / 2) / k) / rad;
  }

  class PetRoom {
    get compat() {return !!(root.PetBoot && root.PetBoot.renderer && root.PetBoot.renderer.indexOf('three') === 0);}
    constructor(pet, room, log) {
      this.pet = pet; this.room = room; this.log = log || function () {};
      this.enabled = false; this.requested = false; this.loaded = false; this.failed = false;
      this.theme = DEFAULT_THEME; this.themeShown = DEFAULT_THEME; this.themeBusy = false;
      this.decor = null; this.decorShown = null; this.textures = {}; this.original = null;
      this.petDefaults = null; this.petFov = null; this.roomK = null; this.petReady = false; this.measuring = false;
      // Renderer chỉ biết sau PetBoot.start(); thẻ phòng chỉ nghe sự kiện khi là model-viewer thật.
      if (room) {
        room.addEventListener('load', () => this.onLoad());
        room.addEventListener('error', () => this.onError('load'));
        pet.addEventListener('camera-change', () => this.sync());
        root.addEventListener('resize', () => {this.petFov = null; this.roomK = null; this.applyView(); this.sync();});
      }
    }
    /** Gọi mỗi lần app gửi trạng thái (khoảng 20 lần/giây): chỉ làm việc khi có gì đổi. */
    receive(state, petReady) {
      const on = !!(state && state.room && state.room3d) && !this.failed;
      // Góc nhìn Pet phụ thuộc khung của model đã tải: đo lại khi Pet vừa sẵn sàng.
      if (petReady && !this.petReady) {this.petReady = true; this.petFov = null; if (on && this.enabled) this.applyView();}
      this.theme = themeName(state && state.room3d);
      this.decor = decorKey(state && state.decor);
      if (on !== this.enabled) {
        this.enabled = on;
        document.body.classList.toggle('room3d', on);
        this.applyView();
        this.log('room_mode on=' + on);
      }
      if (on && petReady && !this.requested) this.request();
      if (this.loaded) {this.syncDecor(); this.syncTheme();}
      this.syncVisible();
    }
    request() {
      this.requested = true;
      this.log('room_requested');
      if (this.compat) {
        if (typeof this.pet.setRoom !== 'function') {this.onError('compat_no_room'); return;}
        this.pet.setRoom(ROOM_URL).then(() => this.onLoad(), () => this.onError('compat_load'));
      } else if (this.room) {
        this.room.setAttribute('src', ROOM_URL);
      } else this.onError('no_element');
    }
    onLoad() {
      if (this.failed) return;
      this.loaded = true;
      this.log('room_loaded');
      this.syncDecor(); this.syncTheme(); this.applyView(); this.sync(); this.syncVisible();
    }
    onError(reason) {
      this.failed = true; this.enabled = false;
      document.body.classList.remove('room3d');
      if (this.room) this.room.classList.remove('shown');
      this.applyView();
      this.log('room_failed reason=' + reason);
    }
    syncVisible() {
      if (this.room) this.room.classList.toggle('shown', this.enabled && this.loaded && !this.compat);
      if (this.compat && typeof this.pet.setRoomVisible === 'function') this.pet.setRoomVisible(this.enabled && this.loaded);
    }
    materials() {
      if (this.compat) return typeof this.pet.roomMaterials === 'function' ? this.pet.roomMaterials() : [];
      return this.room && this.room.model ? this.room.model.materials : [];
    }
    syncDecor() {
      if (this.decor === this.decorShown) return;
      const shown = new Set(this.decor ? this.decor.split(',') : []);
      let found = 0;
      for (const material of this.materials()) {
        const alpha = decorAlpha(material.name, shown);
        if (alpha === null) continue;
        found++;
        if (this.compat) {material.visible = alpha > 0; continue;}
        const f = material.pbrMetallicRoughness.baseColorFactor;
        material.pbrMetallicRoughness.setBaseColorFactor([f[0], f[1], f[2], alpha]);
      }
      if (this.compat && typeof this.pet.redraw === 'function') this.pet.redraw();
      this.decorShown = this.decor;
      this.log('room_decor decor=' + (this.decor || 'none') + ' materials=' + found);
    }
    async syncTheme() {
      if (this.themeBusy || this.theme === this.themeShown) return;
      const theme = this.theme, url = theme === DEFAULT_THEME ? null : '../rooms/room_' + theme + '.jpg';
      this.themeBusy = true;
      try {
        if (this.compat) await this.pet.setRoomTexture(url);
        else {
          const shell = this.materials().find(m => m.name === 'Room_shell');
          const slot = shell && shell.pbrMetallicRoughness.baseColorTexture;
          if (!slot) throw new Error('no Room_shell');
          if (!this.original) this.original = slot.texture;
          if (url && !this.textures[url]) this.textures[url] = await this.room.createTexture(url);
          slot.setTexture(url ? this.textures[url] : this.original);
        }
        this.themeShown = theme;
        this.log('room_theme theme=' + theme);
      } catch (e) {
        this.log('room_theme_failed theme=' + theme + ' reason=' + (e && e.message));
        this.themeShown = theme;  // không thử lại liên tục; giữ ảnh đang có
      } finally {this.themeBusy = false;}
      if (this.theme !== this.themeShown) this.syncTheme();
    }
    /** Đặt góc nhìn Pet theo chế độ có/không phòng 3D (chỉ model-viewer; renderer tương thích tự canh khung). */
    applyView() {
      const pet = this.pet;
      if (this.compat || !pet || !pet.getAttribute) return;
      if (!this.petDefaults) this.petDefaults = {
        fov: pet.getAttribute('field-of-view'), minFov: pet.getAttribute('min-field-of-view'),
        maxFov: pet.getAttribute('max-field-of-view'), target: pet.getAttribute('camera-target'),
        maxOrbit: pet.getAttribute('max-camera-orbit')};
      const d = this.petDefaults;
      if (!this.enabled) {
        ['field-of-view', 'min-field-of-view', 'max-field-of-view'].forEach((a, i) =>
          pet.setAttribute(a, [d.fov, d.minFov, d.maxFov][i]));
        pet.setAttribute('camera-target', d.target); pet.setAttribute('max-camera-orbit', d.maxOrbit);
        return;
      }
      pet.setAttribute('camera-target', ROOM_VIEW.target);
      pet.setAttribute('max-camera-orbit', ROOM_VIEW.maxOrbit);
      this.setFov(pet, this.petFov || ROOM_VIEW.fov);
      // Đo một lần: model-viewer nới góc theo khung Pet; bù lại để góc thật đúng ROOM_VIEW.fov.
      if (!this.petFov && this.petReady && !this.measuring && typeof pet.getFieldOfView === 'function') {
        this.measuring = true;
        Promise.resolve(pet.updateComplete).then(() => {
          if (typeof pet.jumpCameraToGoal === 'function') pet.jumpCameraToGoal();
          requestAnimationFrame(() => {
            this.measuring = false;
            // Góc đặt đọc ngay lúc đo (có thể đã đổi trong lúc chờ), góc thật đọc từ camera.
            const set = parseFloat(pet.getAttribute('field-of-view')), actual = pet.getFieldOfView();
            if (!this.enabled || this.petFov || !isFinite(set) || !isFinite(actual) || actual <= 0) return;
            this.petFov = compensatedFov(ROOM_VIEW.fov, set, actual);
            this.setFov(pet, this.petFov);
            this.log('room_view pet_fov=' + this.petFov.toFixed(2) + ' measured=' + actual.toFixed(2));
            this.sync();
          });
        });
      }
    }
    setFov(el, deg) {
      const v = deg.toFixed(3) + 'deg';
      el.setAttribute('min-field-of-view', v); el.setAttribute('max-field-of-view', v); el.setAttribute('field-of-view', v);
    }
    /** Phòng đi theo đúng góc nhìn của Pet. */
    sync() {
      const pet = this.pet, room = this.room;
      if (this.compat || !this.enabled || !this.loaded || !room || typeof pet.getCameraOrbit !== 'function') return;
      const o = pet.getCameraOrbit(), t = pet.getCameraTarget();
      room.cameraOrbit = o.theta + 'rad ' + o.phi + 'rad ' + o.radius + 'm';
      room.cameraTarget = t.x + 'm ' + t.y + 'm ' + t.z + 'm';
      const want = pet.getFieldOfView();
      if (isFinite(want) && want > 0) {
        if (this.roomK === null && typeof room.getFieldOfView === 'function') {
          // Đo một lần hệ số model-viewer nới góc theo khung phòng (sau khi phòng tải xong).
          const set = parseFloat(room.getAttribute('field-of-view')) || ROOM_VIEW.fov;
          const actual = room.getFieldOfView();
          const k = Math.tan(actual * Math.PI / 360) / Math.tan(set * Math.PI / 360);
          this.roomK = isFinite(k) && k > 0 ? k : 1;
          this.log('room_view room_k=' + this.roomK.toFixed(3));
        }
        const k = this.roomK || 1;
        this.setFov(room, 2 * Math.atan(Math.tan(want * Math.PI / 360) / k) * 180 / Math.PI);
      }
      if (typeof room.jumpCameraToGoal === 'function') Promise.resolve(room.updateComplete).then(() => room.jumpCameraToGoal());
    }
  }

  root.PetRoom = PetRoom;
  if (typeof module !== 'undefined' && module.exports) module.exports = {PetRoom, themeName, decorKey, decorAlpha, compensatedFov, ROOM_VIEW};
})(typeof window === 'undefined' ? globalThis : window);
