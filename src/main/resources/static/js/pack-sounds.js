const packSounds = (() => {
  const AudioEngine = window.AudioContext || window.webkitAudioContext;
  const toggle = document.querySelector('[data-pack-sound]');
  const preferenceKey = 'battlecards-sound-effects';
  let enabled = true;
  let context;
  let volume;
  let noise;

  try {
    enabled = localStorage.getItem(preferenceKey) !== 'off';
  } catch {
    // Sound remains usable when browser storage is unavailable.
  }

  function unlock() {
    if (!AudioEngine || !enabled) return;
    if (!context) {
      try {
        context = new AudioEngine();
      } catch {
        if (toggle) toggle.hidden = true;
        return;
      }
      volume = context.createGain();
      volume.gain.value = .58;
      const compressor = context.createDynamicsCompressor();
      compressor.threshold.value = -15;
      compressor.ratio.value = 5;
      volume.connect(compressor).connect(context.destination);
      noise = context.createBuffer(1, context.sampleRate, context.sampleRate);
      const samples = noise.getChannelData(0);
      for (let index = 0; index < samples.length; index++) samples[index] = Math.random() * 2 - 1;
    }
    if (context.state !== 'running') void context.resume().catch(() => {});
  }

  function envelope(source, time, duration, level, attack = .009) {
    const gain = context.createGain();
    gain.gain.setValueAtTime(.0001, time);
    gain.gain.exponentialRampToValueAtTime(level, time + attack);
    gain.gain.exponentialRampToValueAtTime(.0001, time + duration);
    source.connect(gain).connect(volume);
  }

  function tone(time, frequency, duration, level, type = 'sine', endFrequency = frequency) {
    const oscillator = context.createOscillator();
    oscillator.type = type;
    oscillator.frequency.setValueAtTime(frequency, time);
    oscillator.frequency.exponentialRampToValueAtTime(endFrequency, time + duration);
    envelope(oscillator, time, duration, level);
    oscillator.start(time);
    oscillator.stop(time + duration);
  }

  function texture(time, duration, level, frequency, endFrequency = frequency) {
    const source = context.createBufferSource();
    const filter = context.createBiquadFilter();
    source.buffer = noise;
    filter.type = 'bandpass';
    filter.Q.value = .8;
    filter.frequency.setValueAtTime(frequency, time);
    filter.frequency.exponentialRampToValueAtTime(endFrequency, time + duration);
    source.connect(filter);
    envelope(filter, time, duration, level, .004);
    source.start(time, Math.random() * .55, duration);
  }

  function bell(time, frequency, duration, level) {
    tone(time, frequency, duration, level);
    tone(time, frequency * 2.76, duration * .48, level * .2);
  }

  const raritySounds = {
    common(time) {
      tone(time, 435, .16, .12, 'triangle', 375);
    },
    uncommon(time) {
      tone(time, 392, .18, .14, 'triangle');
      tone(time + .075, 523, .22, .11, 'triangle');
    },
    rare(time) {
      [587, 880, 1175].forEach((pitch, index) => bell(time + index * .055, pitch, .34, .13));
    },
    epic(time) {
      texture(time, .31, .13, 500, 2750);
      tone(time, 128, .38, .22, 'sine', 58);
      [349, 523, 698].forEach((pitch, index) => bell(time + index * .08, pitch, .49, .16));
    },
    legendary(time) {
      texture(time, .44, .23, 440, 7600);
      tone(time, 110, .65, .33, 'sine', 42);
      [262, 392, 523, 659, 784, 1047].forEach((pitch, index) => bell(time + index * .069, pitch, .72, .18));
    }
  };

  function playRip() {
    unlock();
    if (!enabled || !context) return;
    const time = context.currentTime + .015;
    texture(time, .27, .29, 1800, 5600);
    [.035, .063, .097, .145].forEach((offset, index) => texture(time + offset, .045, .24, 2700 + index * 640));
    tone(time + .11, 148, .28, .27, 'sine', 49);
    bell(time + .23, 1047, .37, .11);
  }

  function playReveal(rarity, delay = 0) {
    unlock();
    if (!enabled || !context) return;
    const time = context.currentTime + .015 + delay;
    texture(time, .15, .2, 4200, 950);
    texture(time + .08, .075, .13, 1150);
    (raritySounds[rarity] || raritySounds.common)(time + .2);
  }

  function playCoins() {
    unlock();
    if (!enabled || !context) return;
    const time = context.currentTime + .015;
    [920, 1240, 1560].forEach((pitch, index) => {
      const clink = time + index * .069;
      texture(clink, .049, .1, 4200);
      bell(clink, pitch, .43, .2);
    });
  }

  if (toggle && AudioEngine) {
    toggle.hidden = false;
    toggle.setAttribute('aria-pressed', String(enabled));
    toggle.addEventListener('click', () => {
      enabled = !enabled;
      toggle.setAttribute('aria-pressed', String(enabled));
      try {
        localStorage.setItem(preferenceKey, enabled ? 'on' : 'off');
      } catch {
        // Keep the setting for the current page.
      }
      if (context) volume.gain.setTargetAtTime(enabled ? .58 : 0, context.currentTime, .025);
      if (enabled) {
        unlock();
        if (context) bell(context.currentTime + .015, 587, .21, .1);
      }
    });
  }

  return { unlock, playRip, playReveal, playCoins };
})();
