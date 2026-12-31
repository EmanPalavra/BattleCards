/* Original recorded one-shots, shared volume and motion preferences. */
window.arenaSound = (() => {
  const key = 'battlecards-shop-preferences';
  const settings = { master: 80, effects: 80, mute: false, reduced: false };
  const AudioEngine = window.AudioContext || window.webkitAudioContext;
  const media = matchMedia('(prefers-reduced-motion: reduce)');
  const files = ['draw','fallen','victory','cinematic-draw','cinematic-summon','cinematic-strike','cinematic-guard','cinematic-magic','cinematic-trap','cinematic-phase','cinematic-hit',
    'summon-standard','summon-refined','summon-powerful','summon-legendary','attack-standard','attack-powerful','attack-legendary'];
  const samples = new Map(), pending = new Map(), last = new Map(), playing = new Set();
  let ctx, bus, compressor;
  try {
    const saved = JSON.parse(localStorage.getItem(key));
    if (saved) {
      for (const n of ['master','effects']) if (Number.isFinite(saved[n])) settings[n] = Math.max(0, Math.min(100, saved[n]));
      settings.mute = saved.mute === true; settings.reduced = saved.reduced === true;
    } else settings.mute = localStorage.getItem('battlecards-sound-effects') === 'off';
  } catch {}
  // Fetch once; decoding starts after the first user gesture.
  const base = document.currentScript?.src ? new URL('../audio/arena/', document.currentScript.src) : new URL('/audio/arena/', location.href);
  function request(name) {
    if (!pending.has(name)) pending.set(name, fetch(new URL(name + '.wav', base), {cache: 'force-cache'})
      .then(r => r.ok ? r.arrayBuffer() : null).catch(() => null));
    return pending.get(name);
  }
  // Download in the background rather than competing with the initial board render.
  async function preload() {
    for (const name of files) {
      if (!samples.has(name)) await request(name);
    }
  }
  if ('requestIdleCallback' in window) requestIdleCallback(() => void preload(), {timeout: 800});
  else setTimeout(() => void preload(), 0);
  const reduced = () => settings.reduced || media.matches;
  const volume = () => settings.mute ? 0 : settings.master * settings.effects / 10000;
  function set(name, value) {
    settings[name] = value;
    if (bus) bus.gain.setTargetAtTime(volume() * .8, ctx.currentTime, .05);
    try { localStorage.setItem(key, JSON.stringify(settings)); } catch {}
  }
  let decoded;
  async function unlock() {
    if (!AudioEngine || settings.mute) return;
    try {
      if (!ctx) {
        ctx = new AudioEngine(); bus = ctx.createGain(); bus.gain.value = volume() * .8;
        compressor = ctx.createDynamicsCompressor(); compressor.threshold.value = -13; compressor.ratio.value = 5;
        bus.connect(compressor).connect(ctx.destination);
        decoded = (async () => {
          for (const name of files) {
            const data = await request(name);
            if (data) try { samples.set(name, await ctx.decodeAudioData(data)); } catch {}
            pending.delete(name);
          }
        })();
      }
      if (ctx.state === 'suspended') await ctx.resume();
      await decoded;
    } catch {}
  }
  const cues = {
    SELECT: ['draw',.12], DRAW: ['cinematic-draw',.55], DEPLOY: ['cinematic-summon',1.15], UNDO: ['draw',.35],
    ATTACK: ['cinematic-strike',.88], DAMAGE: ['cinematic-hit',.45], BLOCK: ['cinematic-guard',.95], FALLEN: ['fallen',.75],
    MAGIC: ['cinematic-magic',.9], HEAL: ['cinematic-magic',.40], TRAP_SET: ['cinematic-draw',.6], TRAP_TRIGGER: ['cinematic-trap',.92],
    STANCE: ['cinematic-guard',.33], EFFECT: ['cinematic-magic',.35], PHASE: ['cinematic-phase',.31],
    VICTORY: ['victory',1], DEFEAT: ['fallen',.7], DRAW_RESULT: ['cinematic-phase',.45], RESULT: ['victory',.7]
  };
  const summons = { STANDARD: ['summon-standard',.93], REFINED: ['summon-refined',.98], POWERFUL: ['summon-powerful',1], LEGENDARY: ['summon-legendary',1.05] };
  const attacks = { STANDARD: ['attack-standard',.92], REFINED: ['cinematic-strike',.87], POWERFUL: ['attack-powerful',.97], LEGENDARY: ['attack-legendary',1] };
  function playSample([name,level]) {
    const buffer = samples.get(name);
    if (!buffer) return;
    const now = ctx.currentTime, prior = last.get(name) ?? -10;
    if (now - prior < (name === 'cinematic-phase' || name === 'cinematic-magic' ? 1.8 : .24)) return;
    last.set(name,now);
    const source = ctx.createBufferSource(), gain = ctx.createGain();
    source.buffer = buffer; gain.gain.value = level; source.connect(gain).connect(bus); playing.add(source); source.onended = () => {playing.delete(source); source.disconnect(); gain.disconnect();}; source.start();
  }
  function play(type, tier = 'STANDARD') {
    if (!ctx || ctx.state !== 'running' || settings.mute || !cues[type]) return;
    try {
      const variant = type === 'DEPLOY' ? summons[tier] : type === 'ATTACK' ? attacks[tier] : null;
      playSample(variant && samples.has(variant[0]) ? variant : cues[type]);
      // Strong support cards get a subtle extra resonance only when revealed/activated.
      if (['MAGIC','TRAP_TRIGGER'].includes(type) && ['POWERFUL','LEGENDARY'].includes(tier)) {
        const accent = summons[tier];
        if (samples.has(accent[0])) playSample([accent[0], .27]);
      }
    } catch {}
  }
  function stop() { for (const source of playing) try {source.stop();} catch {} }
  window.addEventListener('pagehide', stop);
  document.addEventListener('visibilitychange', () => { if (document.hidden) stop(); });
  return { settings, set, reduced, unlock, play, stop };
})();
