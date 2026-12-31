/* Native domain owns actions. This controller only presents body/jaw state. */
(function (root) {
  'use strict';
  // Mọi Pet dùng chung tên clip. Pet cũ thiếu vài clip mới thì phát clip gần nhất thay vì báo lỗi.
  const FALLBACK = {ThinkChin: ['Think'], WalkBackForth: ['Walk'], Ballet: ['Hello', 'Idle'], SleepDown: ['Sleep'],
    // Bản iOS Demo 22/12/2026: clip cảm xúc mới; Pet chưa có thì dùng clip gần nhất.
    Angry: ['RaiseHand', 'Idle'], Cry: ['Apologize', 'Idle'], Dance: ['Ballet', 'Hello', 'Idle']};
  function resolveClip(available, name) {
    if (available.includes(name)) return name;
    for (const other of FALLBACK[name] || []) if (available.includes(other)) return other;
    throw new Error('Missing Pet clip: ' + name);
  }
  class PetPlayback {
    constructor(viewer) {
      this.viewer = viewer; this.latest = null; this.bodyKey = null;
      this.jawKey = null; this.generation = 0; this.active = true; this.resumePlaying = false;
    }
    async apply(requested) {
      const viewer = this.viewer;
      const state = Object.assign({}, requested, {
        clip: resolveClip(viewer.availableAnimations, requested.clip),
        jaw: resolveClip(viewer.availableAnimations, requested.jaw)});
      this.latest = requested;
      if (!this.active) return;
      const generation = ++this.generation;
      const key = state.clip + ':' + state.version;
      if (this.bodyKey !== key) {
        viewer.animationName = state.clip;
        await viewer.updateComplete;
        if (generation !== this.generation || !this.active) return;
        viewer.timeScale = state.speed;
        viewer.currentTime = 0;
        viewer.play({repetitions: state.loop ? Infinity : 1});
        if (typeof console !== 'undefined') console.info('PetMetrics stage=clip_started clip=' + state.clip + ' version=' + state.version);
        this.bodyKey = key;
        // A resumed/finished body may clear appended tracks. Reapply one jaw only.
        this.jawKey = null;
      }
      const jawKey = state.jaw + ':' + state.jawSpeed;
      if (this.jawKey !== jawKey) {
        [...viewer.appendedAnimations].forEach(name => viewer.detachAnimation(name, {fade:false}));
        viewer.appendAnimation(state.jaw, {weight:1, timeScale:state.jawSpeed / state.speed,
          repetitions:Infinity, fade:false, time:0});
        this.jawKey = jawKey;
        if (typeof console !== 'undefined') console.info('PetMetrics stage=jaw jaw=' + state.jaw);
      }
    }
    async setActive(active) {
      if (this.active === active) return;
      this.active = active; ++this.generation;
      if (!active) {
        this.resumePlaying = !this.viewer.paused; this.viewer.pause(); return;
      }
      if (this.resumePlaying && this.bodyKey !== null) {
        this.viewer.play({repetitions:this.latest.loop ? Infinity : 1});
        this.jawKey = null;
      }
      if (this.latest) await this.apply(this.latest);
    }
  }
  root.PetPlayback = PetPlayback;
  if (typeof module !== 'undefined' && module.exports) module.exports = {PetPlayback, resolveClip};
})(typeof window === 'undefined' ? globalThis : window);
