const packSounds = (() => {
  const AudioEngine = window.AudioContext || window.webkitAudioContext;
  const root = document.querySelector('[data-audio-root]')?.dataset.audioRoot;
  const key = 'battlecards-shop-preferences';
  const settings = { master: 80, effects: 80, mute: false, reduced: false };
  try {
    const saved = JSON.parse(localStorage.getItem(key));
    if (saved) {
      for (const name of ['master', 'effects']) {
        if (Number.isFinite(saved[name])) settings[name] = Math.max(0, Math.min(100, saved[name]));
      }
      settings.mute = saved.mute === true;
      settings.reduced = saved.reduced === true;
    } else {
      settings.mute = localStorage.getItem('battlecards-sound-effects') === 'off';
    }
  } catch {
    // Audio and motion settings still work in memory.
  }

  const supported = !!(AudioEngine && root);
  const media = matchMedia('(prefers-reduced-motion: reduce)');
  const scope = document.querySelector('[data-shop-preferences]');
  const downloaded = new Map();
  const decoded = new Map();
  const groups = new Map([
    ['foil', { limit: 2 }], ['card', { limit: 2 }], ['rarity', { limit: 1 }],
    ['coins', { limit: 4 }], ['confirmation', { limit: 1 }]
  ]);
  const lastVariation = new Map();
  let context;
  let master;
  let effects;

  for (const group of groups.values()) {
    group.active = new Set();
    group.generation = 0;
  }

  function reduced() {
    return settings.reduced || media.matches;
  }

  function applySettings() {
    document.documentElement.toggleAttribute('data-reduced-pack-effects', reduced());
    if (!context) return;
    master.gain.setTargetAtTime(settings.mute ? 0 : settings.master / 100, context.currentTime, .017);
    effects.gain.setTargetAtTime(settings.effects / 100, context.currentTime, .017);
  }

  if (scope) {
    for (const [attribute, name] of [
      ['master-volume', 'master'], ['effects-volume', 'effects'],
      ['pack-sound', 'mute'], ['reduced-effects', 'reduced']
    ]) {
      const field = scope.querySelector('[data-' + attribute + ']');
      const range = field.type === 'range';
      if (range) field.value = settings[name];
      else field.checked = settings[name];

      field.addEventListener(range ? 'input' : 'change', () => {
        settings[name] = range ? field.valueAsNumber : field.checked;
        applySettings();
        if (settings.mute) stop();
        if (name === 'reduced') document.dispatchEvent(new Event('packmotionchange'));
        try { localStorage.setItem(key, JSON.stringify(settings)); } catch {}
      });
    }
    if (!supported) scope.querySelectorAll('[data-audio-control]').forEach(control => control.hidden = true);
    scope.hidden = false;
  }
  applySettings();
  media.addEventListener('change', () => {
    applySettings();
    document.dispatchEvent(new Event('packmotionchange'));
  });

  function request(name) {
    if (!downloaded.has(name)) {
      downloaded.set(name, fetch(root + 'shop-v2/' + name + '.wav', { cache: 'force-cache' })
        .then(response => response.ok ? response : fetch(root + name + '.ogg', { cache: 'force-cache' }))
        .then(response => response.ok ? response.arrayBuffer() : null)
        .catch(() => null));
    }
    return downloaded.get(name);
  }

  function buffer(name) {
    if (!decoded.has(name)) {
      decoded.set(name, request(name)
        .then(bytes => bytes && context.decodeAudioData(bytes.slice(0)))
        .catch(() => null));
    }
    return decoded.get(name);
  }

  function preload(names) {
    if (!supported) return;
    for (const name of names) {
      if (context) void buffer(name);
      else void request(name);
    }
  }

  function unlock() {
    if (!supported || settings.mute) return;
    if (!context) {
      try { context = new AudioEngine(); } catch { return; }
      effects = context.createGain();
      master = context.createGain();
      const limiter = context.createDynamicsCompressor();
      limiter.threshold.value = -9;
      limiter.knee.value = 8;
      limiter.ratio.value = 5;
      limiter.attack.value = .003;
      limiter.release.value = .16;
      effects.connect(master).connect(limiter).connect(context.destination);
      master.gain.value = settings.master / 100;
      effects.gain.value = settings.effects / 100;
      preload(downloaded.keys());
    }
    if (context.state === 'suspended' || context.state === 'interrupted') {
      void context.resume().catch(() => {});
    }
  }

  function release(group, voice) {
    group.active.delete(voice);
    const now = context.currentTime;
    voice.gain.gain.cancelScheduledValues(now);
    voice.gain.gain.setTargetAtTime(0, now, .012);
    voice.source.stop(now + .045);
  }

  function stop(...names) {
    for (const name of names.length ? names : groups.keys()) {
      const group = groups.get(name);
      group.generation++;
      for (const voice of group.active) release(group, voice);
    }
  }

  function audible() {
    return !settings.mute && settings.master > 0 && settings.effects > 0 && !document.hidden;
  }

  async function play(name, groupName, gain, rate = 1) {
    if (!context || !audible()) return;
    const group = groups.get(groupName);
    const generation = group.generation;
    const requestedAt = performance.now();
    const clip = await buffer(name);
    if (context.state === 'suspended' && audible() && generation === group.generation) {
      await context.resume().catch(() => {});
    }
    if (!clip || generation !== group.generation || !audible()
        || context.state !== 'running' || performance.now() - requestedAt > 220) return;

    while (group.active.size >= group.limit) release(group, group.active.values().next().value);
    const source = context.createBufferSource();
    const trim = context.createGain();
    const voice = { source, gain: trim };
    source.buffer = clip;
    source.playbackRate.value = rate;
    trim.gain.value = gain;
    source.connect(trim).connect(effects);
    group.active.add(voice);
    source.addEventListener('ended', () => {
      group.active.delete(voice);
      source.disconnect();
      trim.disconnect();
    }, { once: true });
    source.start();
  }

  function vary(name, count, group, gain) {
    const previous = lastVariation.get(name);
    const candidates = Array.from({ length: count }, (_, index) => index + 1).filter(index => index !== previous);
    const next = candidates[Math.floor(Math.random() * candidates.length)];
    lastVariation.set(name, next);
    void play(name + '-' + next, group, gain, .97 + Math.random() * .06);
  }

  const essentials = [
    'packs/tear', 'packs/separate', 'packs/shimmer', 'cards/stack', 'cards/place',
    'coins/movement', 'coins/settle', 'interface/confirm',
    ...['packs/rustle', 'cards/slide', 'cards/flip'].flatMap(name => [1, 2, 3].map(index => name + '-' + index)),
    ...[1, 2, 3, 4].map(index => 'coins/contact-' + index),
    ...['common', 'rare', 'super-rare', 'ultra-rare', 'secret-rare', 'ultimate-rare', 'astral-rare']
      .map(tier => 'rarity/' + tier)
  ];
  if (supported) {
    const load = () => preload(essentials);
    if ('requestIdleCallback' in window) requestIdleCallback(load, { timeout: 600 });
    else window.setTimeout(load, 0);
  }
  window.addEventListener('pagehide', () => stop());
  document.addEventListener('visibilitychange', () => { if (document.hidden) stop(); });

  return { play, vary, unlock, preload, reduced, stop };
})();
