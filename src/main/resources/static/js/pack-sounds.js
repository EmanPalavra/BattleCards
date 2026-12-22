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

  function crystal(time, pitch, decay, volume) {
    tone(time, pitch, decay, volume, 'triangle');
    tone(time, pitch * 1.995, decay * .67, volume * .29);
    tone(time + .008, pitch * 3.01, decay * .31, volume * .13);
    tone(time + .083, pitch * .997, decay * .61, volume * .17);
  }

  const raritySounds = {
    common(time) {
      tone(time, 435, .16, .12, 'triangle', 375);
    },
    rare(time) {
      tone(time, 392, .18, .14, 'triangle');
      tone(time + .075, 523, .22, .11, 'triangle');
    },
    'super-rare'(time) {
      crystal(time, 587, .30, .12);
      crystal(time + .07, 880, .39, .12);
    },
    'ultra-rare'(time) {
      texture(time, .14, .14, 3100, 1200);
      tone(time, 155, .24, .22, 'sine', 83);
      [392, 494, 587, 784].forEach((pitch, i) => crystal(time + i * .043, pitch, .49, .133));
    },
    'secret-rare'(time) {
      tone(time, 164, .36, .24, 'sine', 82);
      texture(time, .24, .12, 2800, 6400);
      [330, 494, 659, 784, 988, 1319].forEach((pitch, i) => crystal(time + i * .046, pitch, .59, .125));
    },
    'ultimate-rare'(time) {
      tone(time, 146, .5, .30, 'sine', 64);
      tone(time, 221, .28, .14, 'triangle', 117);
      texture(time, .28, .16, 2100, 520);
      [294, 440, 587].forEach((pitch, i) => crystal(time + i * .031, pitch, .64, .15));
      [740, 880, 1175].forEach((pitch, i) => crystal(time + .19 + i * .061, pitch, .64, .16));
    },
    'astral-rare'(time) {
      tone(time, 131, .62, .34, 'sine', 56);
      texture(time, .40, .18, 650, 7200);
      [262, 392, 523, 659].forEach((pitch, i) => crystal(time + i * .034, pitch, .79, .13));
      [784, 1047, 1319, 1568].forEach((pitch, i) => crystal(time + .18 + i * .057, pitch, .76, .15));
      [523, 659, 1047].forEach(pitch => crystal(time + .41, pitch, .72, .08));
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

  function playReveal(rarity, delay = 0, impact = .2) {
    unlock();
    if (!enabled || !context) return;
    const time = context.currentTime + .015 + delay;
    texture(time, .15, .2, 4200, 950);
    texture(time + .08, .075, .13, 1150);
    if (impact >= .33) {
      texture(time + .08, impact - .09, .13, 360, 3100);
      tone(time + .09, 142, impact - .08, .08, 'sine', 280);
    }
    (raritySounds[rarity] || raritySounds.common)(time + impact);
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
