(() => {
  const rarities = {
    common: { turn: 390, cue: 270, gain: .39, lead: 65 },
    rare: { turn: 440, cue: 670, gain: .49, lead: 70 },
    'super-rare': { turn: 520, cue: 970, gain: .55, lead: 75 },
    'ultra-rare': { turn: 670, cue: 1440, gain: .65, rings: 1, lead: 75 },
    'secret-rare': { turn: 850, cue: 1940, gain: .70, rings: 1, sparks: 4, lead: 330 },
    'ultimate-rare': { turn: 960, cue: 1950, gain: .76, rings: 1, sparks: 5, lead: 180 },
    'astral-rare': { turn: 1370, cue: 3120, gain: .77, rings: 2, sparks: 9, lead: 475 }
  };
  const tierOrder = Object.keys(rarities);
  const claimForm = document.querySelector('[data-claim-coins]');
  const claimButton = claimForm.querySelector('button');
  const wallet = document.querySelector('.wallet');
  const walletNumber = wallet.querySelector('strong');
  let shopBusy = false;
  let openingBusy = false;

  const packAudio = ['foil', 'card', 'rarity', 'confirmation'];
  // Animation completion must never be a prerequisite for accessing purchased cards.
  async function boundedWait(promises, limit = 2200) {
    let timeout;
    try {
      await Promise.race([
        Promise.allSettled(promises),
        new Promise(resolve => { timeout = setTimeout(resolve, limit); })
      ]);
    } finally {
      clearTimeout(timeout);
    }
  }

  function waitForAnimations(...elements) {
    const pending = elements.flatMap(element => {
      try {
        return (element?.getAnimations?.() || []).filter(animation =>
          animation.playState !== 'paused' && Number.isFinite(animation.effect?.getComputedTiming().endTime)
        ).map(animation => animation.finished);
      } catch {
        return [];
      }
    });
    return boundedWait(pending);
  }

  function afterPaint() {
    return new Promise(resolve => {
      let second;
      const finish = () => {
        clearTimeout(timeout);
        cancelAnimationFrame(first);
        if (second !== undefined) cancelAnimationFrame(second);
        resolve();
      };
      const first = requestAnimationFrame(() => { second = requestAnimationFrame(finish); });
      const timeout = setTimeout(finish, 120);
    });
  }

  function setOpeningActivity(active) {
    document.documentElement.toggleAttribute('data-pack-opening-active', active);
    document.dispatchEvent(new Event('packopeningchange'));
  }

  function setOpeningBusy(busy) {
    openingBusy = busy;
    claimButton.setAttribute('aria-disabled', String(busy || shopBusy));
  }

  function watchFoil(surface, foil, isActive, tilt = { x: 0, y: 0, rangeX: 10, rangeY: 12 }) {
    let frame = 0;
    let pointer;
    const reset = () => {
      cancelAnimationFrame(frame);
      frame = 0;
      pointer = undefined;
      foil.removeAttribute('data-reflecting');
      for (const property of ['--inspect-x', '--inspect-y', '--light-x', '--light-y']) {
        foil.style.removeProperty(property);
      }
    };
    surface.addEventListener('pointermove', event => {
      if (event.pointerType === 'touch' || packSounds.reduced() || !isActive()) return;
      pointer = { x: event.clientX, y: event.clientY };
      if (frame) return;
      frame = requestAnimationFrame(() => {
        frame = 0;
        if (!pointer || packSounds.reduced() || !isActive()) return reset();
        const { left, top, width, height } = surface.getBoundingClientRect();
        if (!width || !height) return;
        const x = Math.min(1, Math.max(0, (pointer.x - left) / width));
        const y = Math.min(1, Math.max(0, (pointer.y - top) / height));
        foil.setAttribute('data-reflecting', '');
        foil.style.setProperty('--inspect-x', (tilt.x + (.5 - y) * tilt.rangeX) + 'deg');
        foil.style.setProperty('--inspect-y', (tilt.y + (x - .5) * tilt.rangeY) + 'deg');
        foil.style.setProperty('--light-x', (x * 100) + '%');
        foil.style.setProperty('--light-y', (y * 100) + '%');
      });
    });
    surface.addEventListener('pointerleave', reset);
    surface.addEventListener('pointercancel', reset);
    return reset;
  }

  function watchTearStrip(seal, wrapper, starts, rip) {
    let gesture;
    let ignoreClick = false;

    seal.addEventListener('pointerdown', event => {
      if (!event.isPrimary || event.button !== 0 || !starts()) return;
      gesture = { pointer: event.pointerId, x: event.clientX, width: seal.offsetWidth, ready: false, direction: 1 };
      ignoreClick = false;
      seal.setPointerCapture(event.pointerId);
    });

    function clearGesture(event) {
      if (gesture?.pointer !== event.pointerId) return;
      const finish = event.type === 'pointerup' && gesture.ready;
      const direction = gesture.direction;
      if (event.type === 'pointerup' && event.pointerType !== 'mouse') packSounds.unlock();
      gesture = undefined;
      wrapper.removeAttribute('data-gripped');
      seal.style.removeProperty('--tear-progress');
      seal.style.removeProperty('--tear-from');
      wrapper.style.removeProperty('--grip-progress');
      wrapper.style.removeProperty('--grip-bend');
      if (finish) void rip(true, direction);
    }

    seal.addEventListener('pointermove', event => {
      if (gesture?.pointer !== event.pointerId) return;
      const distance = event.clientX - gesture.x;
      const progress = Math.min(1, Math.abs(distance) / (gesture.width * .57));
      gesture.direction = distance < 0 ? -1 : 1;
      if (Math.abs(distance) > 8) ignoreClick = true;
      seal.style.setProperty('--tear-progress', Math.min(1, progress) * 100 + '%');
      seal.style.setProperty('--tear-from', distance < 0 ? 'right' : 'left');
      wrapper.style.setProperty('--grip-progress', progress.toFixed(3));
      wrapper.style.setProperty('--grip-bend', (gesture.direction * progress * 4).toFixed(2) + 'deg');
      gesture.ready ||= progress >= 1;
      if (gesture.ready && event.pointerType === 'mouse') {
        const direction = gesture.direction;
        clearGesture(event);
        rip(true, direction);
      }
    });

    seal.addEventListener('pointerup', clearGesture);
    seal.addEventListener('lostpointercapture', clearGesture);
    seal.addEventListener('pointercancel', clearGesture);
    seal.addEventListener('click', event => {
      if (!ignoreClick || event.detail === 0) rip(!!event.detail);
    });
  }

  function burst(layer, target, tier, motion) {
    if (!motion.rings && !motion.sparks) return;
    const bounds = layer.getBoundingClientRect();
    const origin = target.getBoundingClientRect();
    const flash = document.createElement('div');
    flash.className = 'opening-burst ' + tier;
    flash.style.setProperty('--burst-x', origin.left + origin.width / 2 - bounds.left + 'px');
    flash.style.setProperty('--burst-y', origin.top + origin.height * .41 - bounds.top + 'px');

    for (let index = 0; index < (motion.rings || 0); index++) {
      const halo = document.createElement('span');
      halo.className = 'opening-halo';
      halo.style.setProperty('--halo-delay', index * 85 + 'ms');
      halo.style.setProperty('--halo-angle', index * 48 + 'deg');
      flash.append(halo);
    }

    const count = motion.sparks || 0;
    for (let index = 0; index < count; index++) {
      const angle = ((index + Math.random()) / count) * 2 * Math.PI;
      const distance = 47 + Math.random() * 52;
      const spark = document.createElement('i');
      spark.className = 'opening-spark';
      spark.style.setProperty('--spark-x', Math.cos(angle) * distance + 'px');
      spark.style.setProperty('--spark-y', Math.sin(angle) * distance + 'px');
      spark.style.setProperty('--spark-size', 2 + Math.random() * 3 + 'px');
      spark.style.setProperty('--spark-time', Math.min(1280, motion.cue * .8) + 'ms');
      spark.style.setProperty('--spark-delay', index * 16 + 'ms');
      flash.append(spark);
    }

    layer.append(flash);
    void waitForAnimations(...flash.children).then(() => flash.remove());
  }

  function updateShop(page, showBalance = true) {
    const confirmed = page.querySelector('.wallet strong')?.textContent.trim();
    if (!confirmed || !/^\d+$/.test(confirmed)) throw new Error('Missing confirmed wallet balance');
    if (showBalance) walletNumber.textContent = confirmed;
    const incoming = new Map(Array.from(page.querySelectorAll('[data-pack-purchase]'),
      form => [form.getAttribute('action'), form]));
    document.querySelectorAll('[data-pack-purchase]').forEach(form => {
      const next = incoming.get(form.getAttribute('action'));
      const button = form.querySelector('button');
      if (next) {
        const nextButton = next.querySelector('button');
        form.elements.purchaseKey.value = next.elements.purchaseKey.value;
        button.disabled = nextButton.disabled;
        button.replaceChildren(...nextButton.childNodes);
      } else {
        button.disabled = true;
        button.textContent = 'Unavailable';
      }
    });
    return Number(confirmed);
  }

  async function submitShopForm(form) {
    const controller = new AbortController();
    const timeout = setTimeout(() => controller.abort(), 20000);
    try {
      const response = await fetch(form.action, {
        method: 'POST',
        body: new URLSearchParams(new FormData(form)),
        headers: { 'X-BattleCards-Fragment': 'shop-update' },
        signal: controller.signal
      });
      if (!response.ok) throw new Error('Shop response failed (' + response.status + ')');
      const page = new DOMParser().parseFromString(await response.text(), 'text/html');
      if (response.redirected && page.querySelector('.auth-form')) {
        window.location.assign(response.url);
        return null;
      }
      return page;
    } finally {
      clearTimeout(timeout);
    }
  }

  async function showCoins(balance) {
    packSounds.stop(...packAudio);
    if (packSounds.reduced() || document.hidden || !claimButton.animate) {
      walletNumber.textContent = balance;
      void packSounds.play('coins/settle', 'coins', .64);
      return;
    }
    const start = Number(walletNumber.textContent);
    const origin = claimButton.querySelector('.reward-coin').getBoundingClientRect();
    const target = wallet.querySelector('.wallet-coin').getBoundingClientRect();
    const layer = document.createElement('div');
    layer.className = 'reward-flight';
    layer.setAttribute('aria-hidden', 'true');
    document.body.append(layer);
    const animations = [];
    const count = 7;
    const flightDuration = 550;
    const launchDelay = 12;
    const flightStep = 11;
    const launchStep = 64;
    const endX = Math.min(innerWidth - 18, Math.max(18, target.left + target.width / 2));
    const endY = Math.min(innerHeight - 22, Math.max(24, target.top + target.height / 2));
    const cancel = () => animations.forEach(animation => animation.cancel());
    const abort = new AbortController();
    const options = { signal: abort.signal };
    window.addEventListener('pagehide', cancel, options);
    window.addEventListener('resize', cancel, options);
    document.addEventListener('packmotionchange', () => { if (packSounds.reduced()) cancel(); }, options);
    document.addEventListener('visibilitychange', () => { if (document.hidden) cancel(); }, options);
    claimButton.classList.add('claim-confirmed');
    void packSounds.play('coins/movement', 'coins', .64);
    let landed = 0;

    try {
      const flights = Array.from({ length: count }, (_, index) => {
        const coin = claimButton.querySelector('.reward-coin').cloneNode(true);
        layer.append(coin);
        const radius = coin.offsetWidth / 2;
        const x = origin.left + origin.width / 2;
        const y = origin.top + origin.height / 2;
        const fan = (index - (count - 1) / 2) * 17;
        const arc = 42 + Math.abs(fan) * .68;
        const bend = Math.max(15, y - arc);
        const spin = index % 2 === 0 ? 1 : -1;
        const pose = (left, top, turn, scale) =>
          'perspective(650px) translate3d(' + (left - radius) + 'px,' + (top - radius) + 'px,0) rotateY(' + turn * spin + 'deg) rotateZ('
          + fan * .8 + 'deg) scale(' + scale + ')';
        const animation = coin.animate([
          { transform: pose(x, y, 0, .55), opacity: 0, easing: 'cubic-bezier(.15,.6,.3,1)' },
          { transform: pose(x + fan, bend, 190, 1), opacity: 1, offset: .28, easing: 'cubic-bezier(.5,.03,.68,.42)' },
          { transform: pose(endX + fan * .2, endY - 5, 515, .7), opacity: 1, offset: .92 },
          { transform: pose(endX, endY, 540, .42), opacity: 0 }
        ], { duration: flightDuration + index * flightStep, delay: launchDelay + index * launchStep, fill: 'both' });
        animations.push(animation);
        return animation.finished.then(() => {
          landed++;
          wallet.dataset.collecting = '';
          walletNumber.textContent = String(start + Math.round((balance - start) * landed / count));
          packSounds.vary('coins/contact', 4, 'coins', .44 + .035 * landed);
        });
      });
      await boundedWait(flights);
      if (animations.every(animation => animation.playState === 'finished')) {
        void packSounds.play('coins/settle', 'coins', .70);
        const ring = document.createElement('span');
        ring.className = 'reward-ring';
        ring.style.left = endX - 18 + 'px';
        ring.style.top = endY - 18 + 'px';
        const credit = document.createElement('span');
        credit.className = 'reward-credit';
        credit.style.left = Math.max(8, Math.min(innerWidth - 85, endX - 12)) + 'px';
        credit.style.top = Math.min(innerHeight - 35, endY + 21) + 'px';
        credit.textContent = '+' + (balance - start);
        layer.append(ring, credit);
        animations.push(wallet.animate([
          { transform: 'scale(1)' }, { transform: 'scale(1.065)', offset: .31 }, { transform: 'scale(1)' }
        ], { duration: 260, easing: 'ease-out' }),
        ring.animate([
          { transform: 'scale(.65)', opacity: .9 }, { transform: 'scale(1.7)', opacity: 0 }
        ], { duration: 430, easing: 'ease-out' }),
        credit.animate([
          { transform: 'translateY(0)', opacity: 0 }, { transform: 'translateY(7px)', opacity: 1, offset: .2 },
          { transform: 'translateY(19px)', opacity: 1, offset: .65 }, { transform: 'translateY(26px)', opacity: 0 }
        ], { duration: 510, easing: 'ease-out' }));
        await boundedWait(animations.map(animation => animation.finished));
      }
    } finally {
      cancel();
      abort.abort();
      layer.remove();
      claimButton.classList.remove('claim-confirmed');
      wallet.removeAttribute('data-collecting');
      walletNumber.textContent = String(balance);
    }
  }

  claimForm.addEventListener('submit', async event => {
    event.preventDefault();
    if (shopBusy || openingBusy) return;
    packSounds.unlock();
    shopBusy = true;
    claimButton.setAttribute('aria-disabled', 'true');
    const messageArea = document.querySelector('[data-pack-messages]');
    try {
      const page = await submitShopForm(claimForm);
      if (!page) return;
      const messages = page.querySelector('[data-pack-messages] .messages');
      const confirmation = page.querySelector('[data-claim-coins]');
      if (!messages || !confirmation) throw new Error('Missing coin claim confirmation');
      const claimed = confirmation.dataset.coinsClaimed === 'true';
      const balance = updateShop(page, !claimed);
      messageArea.replaceChildren(messages);
      if (!claimed) return;

      const panel = document.querySelector('#pack-opening');
      const repeatButton = panel?.querySelector('[data-repeat] button');
      if (repeatButton?.disabled && balance >= Number(repeatButton.dataset.price)
          && panel.querySelector('[data-history]').hidden) {
        repeatButton.disabled = false;
        const status = panel.querySelector('[data-status]');
        status.textContent = status.textContent.replace(' You need more coins to buy another pack.', '');
      }
      await showCoins(balance);
    } catch {
      const error = document.createElement('p');
      error.className = 'notice error';
      error.setAttribute('role', 'alert');
      error.textContent = 'Could not confirm the claim. Refresh the shop to check your balance.';
      messageArea.replaceChildren(error);
    } finally {
      shopBusy = false;
      setOpeningBusy(openingBusy);
    }
  });

  document.addEventListener('submit', event => {
    if (!event.target.matches('[data-pack-purchase]') || event.defaultPrevented) return;
    if (shopBusy || event.target.querySelector('button').disabled) {
      event.preventDefault();
      return;
    }
    shopBusy = true;
    claimButton.setAttribute('aria-disabled', 'true');
    packSounds.stop();
  }, { capture: true });

  window.addEventListener('pageshow', event => {
    if (event.persisted) {
      shopBusy = false;
      setOpeningBusy(openingBusy);
      const completed = document.querySelector('#pack-opening[data-phase="complete"]');
      if (completed) {
        completed.querySelector('[data-repeat] button').removeAttribute('aria-disabled');
        setOpeningActivity(false);
      }
    }
  });

  function setUpOpening(panel) {
    const stage = panel.querySelector('[data-stage]');
    const scene = panel.querySelector('[data-scene]');
    const wrapper = panel.querySelector('[data-wrapper]');
    const seal = panel.querySelector('[data-seal]');
    const stack = panel.querySelector('[data-stack]');
    const hand = panel.querySelector('[data-hand]');
    const effects = panel.querySelector('[data-effects]');
    const status = panel.querySelector('[data-status]');
    const results = panel.querySelector('[data-opening-results]');
    const ripButton = panel.querySelector('[data-rip]');
    const skipButton = panel.querySelector('[data-skip]');
    const allButton = panel.querySelector('[data-reveal-all]');
    const repeat = panel.querySelector('[data-repeat]');
    const repeatButton = repeat.querySelector('button');
    const browse = panel.querySelector('[data-browse]');
    const cards = Array.from(hand.querySelectorAll('[data-card]'));
    const timers = new Set();
    const tiltResets = [];
    const artwork = new Map();
    let revision = 0;
    let revealed = 0;

    const phase = () => panel.dataset.phase;
    const resetTilt = watchFoil(wrapper, panel.querySelector('[data-wrapper-tilt]'),
      () => phase() === 'sealed' && !wrapper.hasAttribute('data-gripped'),
      { x: 5, y: -5, rangeX: 19, rangeY: 44 });

    function cue(delay, action) {
      const timer = window.setTimeout(() => {
        timers.delete(timer);
        if (!document.hidden) action();
      }, delay);
      timers.add(timer);
    }

    function cancelStage(keepGrip = false) {
      revision++;
      timers.forEach(timer => clearTimeout(timer));
      timers.clear();
      packSounds.stop(...(keepGrip ? packAudio.slice(1) : packAudio));
      // Never carry a reveal-all animation into the next pack's scene.
      try { hand.getAnimations?.().forEach(animation => animation.cancel()); } catch {}
      effects.replaceChildren();
      panel.removeAttribute('data-astral');
      panel.removeAttribute('data-unveiling');
      panel.removeAttribute('data-deal-ready');
      for (const card of cards) {
        card.removeAttribute('data-glint');
        card.removeAttribute('data-turning');
      }
      tiltResets.forEach(reset => reset());
    }

    function prepareArtwork(card, priority = false) {
      const index = Number(card.dataset.artIndex);
      if (!Number.isInteger(index) || index < 0 || index > 99) return null;
      const file = index < 76 ? 'cards/bc-' + String(index).padStart(2, '0') + '.webp'
        : index < 84 ? 'arcane-arsenal.png'
        : index < 92 ? 'arcane-expansion-magic.png' : 'arcane-expansion-trap.png';
      if (artwork.has(file)) {
        const entry = artwork.get(file);
        if (priority) entry.image.fetchPriority = 'high';
        return entry;
      }
      const image = new Image();
      image.decoding = 'async';
      if (priority) image.fetchPriority = 'high';
      const entry = { image, settled: false, ready: null };
      const loaded = new Promise(resolve => {
        image.addEventListener('load', resolve, { once: true });
        image.addEventListener('error', resolve, { once: true });
      });
      image.src = panel.dataset.artworkRoot + file;
      entry.ready = (image.decode ? image.decode() : loaded)
        .catch(() => {}).finally(() => { entry.settled = true; });
      artwork.set(file, entry);
      return entry;
    }

    // Two bounded workers prepare only the purchased artwork; a clicked card can jump the queue.
    async function warmArtwork() {
      let next = 0;
      async function worker() {
        while (next < cards.length && panel.isConnected && phase() !== 'complete') {
          const index = next++;
          const entry = prepareArtwork(cards[index], index === 0);
          if (entry) await entry.ready;
        }
      }
      await Promise.all([worker(), worker()]);
    }

    function recoverOpening() {
      if (!panel.isConnected || phase() === 'complete') return;
      void showAll(true, true);
    }

    function grip() {
      if (phase() !== 'sealed' || shopBusy) return false;
      packSounds.unlock();
      wrapper.dataset.gripped = '';
      packSounds.vary('packs/rustle', 3, 'foil', .53);
      return true;
    }

    // Measure the real stack position before switching layout, so every dealt card
    // starts in the same place, including on narrow screens where the hand wraps.
    function prepareDeal() {
      const from = stack.getBoundingClientRect();
      const initial = scene.getBoundingClientRect();
      const originX = from.left + from.width / 2 - initial.left;
      const originY = from.top + from.height / 2 - initial.top;
      const width = stack.offsetWidth;
      scene.style.setProperty('--stack-anchor-x', originX + 'px');
      scene.style.setProperty('--stack-anchor-y', originY + 'px');
      panel.dataset.phase = 'dealing';
      wrapper.hidden = true;
      hand.hidden = false;
      const target = scene.getBoundingClientRect();
      const targets = cards.map(card => card.getBoundingClientRect());
      cards.forEach((card, index) => {
        const bounds = targets[index];
        card.style.setProperty('--deal-origin-x', originX + target.left - bounds.left - bounds.width / 2 + 'px');
        card.style.setProperty('--deal-origin-y', originY + target.top - bounds.top - bounds.height / 2 + 'px');
        card.style.setProperty('--deal-scale', Math.max(.58, Math.min(1.25, width / bounds.width)).toFixed(3));
      });
      panel.dataset.dealReady = '';
    }

    async function rip(gripped = false, direction = 1) {
      try {
        await runRip(gripped, direction);
      } catch {
        recoverOpening();
      }
    }

    async function runRip(gripped = false, direction = 1) {
      if (phase() !== 'sealed' || shopBusy) return;
      packSounds.unlock();
      cancelStage(gripped);
      const ticket = revision;
      const focusWasOnSeal = [ripButton, seal].includes(document.activeElement);
      setOpeningBusy(true);
      wrapper.style.setProperty('--rip-direction', String(direction));
      panel.dataset.phase = 'tearing';
      ripButton.hidden = true;
      seal.hidden = true;
      wrapper.removeAttribute('data-gripped');
      resetTilt();
      status.textContent = 'Opening your pack…';
      const animated = !packSounds.reduced();
      // Keep the stage visible when the opening button is below the pack.
      const stageBounds = stage.getBoundingClientRect();
      if (stageBounds.top < 8 || stageBounds.bottom > innerHeight - 8) {
        stage.scrollIntoView({ block: 'center', behavior: 'instant' });
      }

      if (animated) {
        if (!gripped) packSounds.vary('packs/rustle', 3, 'foil', .43);
        cue(80, () => packSounds.play('packs/tear', 'foil', .78));
        cue(460, () => packSounds.play('packs/separate', 'foil', .57));
        await waitForAnimations(panel.querySelector('[data-strip]'), panel.querySelector('[data-wrapper-body]'));
        if (ticket !== revision) return;

        panel.dataset.phase = 'extracting';
        status.textContent = 'Drawing cards from the opened pack.';
        stack.hidden = false;
        packSounds.vary('cards/slide', 3, 'card', .55);
        cue(340, () => packSounds.play('packs/shimmer', 'foil', .39));
        cue(460, () => packSounds.vary('packs/rustle', 3, 'foil', .39));
        await waitForAnimations(stack, panel.querySelector('[data-wrapper-body]'));
      } else {
        void packSounds.play('packs/tear', 'foil', .62);
      }
      if (ticket !== revision) return;

      if (animated && !packSounds.reduced()) {
        prepareDeal();
        packSounds.vary('cards/slide', 3, 'card', .62);
        cue(205, () => packSounds.vary('cards/slide', 3, 'card', .51));
        cue(565, () => packSounds.play('cards/stack', 'card', .52));
        await waitForAnimations(stack, ...cards);
      } else {
        wrapper.hidden = true;
        hand.hidden = false;
      }
      if (ticket !== revision) return;

      stack.hidden = true;
      panel.removeAttribute('data-deal-ready');
      panel.dataset.phase = 'revealing';
      allButton.hidden = false;
      status.textContent = '0 of ' + cards.length + ' revealed. Choose a card or reveal all.';
      setOpeningBusy(false);
      if (focusWasOnSeal && document.activeElement === document.body) {
        cards[0].querySelector('[data-reveal]').focus({ preventScroll: true });
      }
    }

    function rememberColumns(mounted) {
      const columns = mounted.map(card => getComputedStyle(card).gridTemplateColumns);
      mounted.forEach((card, index) => {
        if (/^\d+(?:\.\d+)?px$/.test(columns[index]) && parseFloat(columns[index]) > 0) {
          card.style.gridTemplateColumns = columns[index];
        }
      });
    }

    // Retain the browser's original track width, avoiding repeated intrinsic sizing
    // of nested 3D grids each time the shared typography fitter measures the card.
    let handWidth = 0;
    const resizeHand = new ResizeObserver(([entry]) => {
      const width = entry.contentRect.width;
      if (!width || width === handWidth) return;
      handWidth = width;
      const mounted = cards.filter(card => card.querySelector('.trading-card'));
      mounted.forEach(card => card.style.removeProperty('grid-template-columns'));
      rememberColumns(mounted);
    });
    resizeHand.observe(hand);

    function mountFace(card) {
      const face = card.querySelector('[data-face]');
      if (!face.querySelector('.trading-card')) {
        face.append(face.querySelector('template').content.cloneNode(true));
        if (document.documentElement.classList.contains('card-inspection-ready')) {
          face.querySelectorAll('[data-inspect-card]').forEach(button => { button.hidden = false; });
        }
        if (!document.hidden) rememberColumns([card]);
      }
      return face;
    }

    function expose(card) {
      const face = mountFace(card);
      if (!card.hasAttribute('data-flipped')) {
        card.dataset.flipped = '';
        card.querySelector('[data-reveal]').hidden = true;
      }
      return face;
    }

    function unlockFace(face) {
      face.inert = false;
      face.removeAttribute('aria-hidden');
    }

    function complete(prefix, restoreFocus, soundDelay) {
      const best = cards.reduce((leader, card) =>
        tierOrder.indexOf(card.dataset.tier) > tierOrder.indexOf(leader.dataset.tier) ? card : leader);
      best.dataset.chase = '';
      results.querySelector('[data-best-pull]').textContent = best.dataset.name + ' · ' + best.dataset.rarity;
      panel.dataset.phase = 'complete';
      setOpeningActivity(false);
      artwork.clear();
      allButton.hidden = true;
      skipButton.hidden = true;
      repeat.hidden = false;
      browse.hidden = false;
      results.hidden = false;
      const summary = 'All ' + cards.length + ' cards added. '
        + results.querySelector('.opening-recap p').textContent + '.';
      status.textContent = prefix + summary + (repeatButton.disabled ? ' You need more coins to buy another pack.' : '');
      if (restoreFocus) (repeatButton.disabled ? browse : repeatButton).focus({ preventScroll: true });
      cue(soundDelay, () => packSounds.play('interface/confirm', 'confirmation', .50));
    }

    async function reveal(card) {
      try {
        await runReveal(card);
      } catch {
        recoverOpening();
      }
    }

    async function runReveal(card) {
      if (phase() !== 'revealing' || openingBusy || shopBusy || card.hasAttribute('data-flipped')) return;
      packSounds.unlock();
      cancelStage();
      const ticket = revision;
      const shouldAnimate = !packSounds.reduced();
      const tier = card.dataset.tier;
      const motion = rarities[tier] || rarities.common;
      const hit = card.querySelector('[data-reveal]');
      const restoreFocus = document.activeElement === hit;
      setOpeningBusy(true);
      panel.dataset.unveiling = '';
      const art = prepareArtwork(card, true);
      if (art && !art.settled && !document.hidden) {
        status.textContent = 'Preparing card artwork.';
        await boundedWait([art.ready], 1200);
        if (ticket !== revision) return;
      }
      if (shouldAnimate && tier === 'astral-rare') panel.dataset.astral = '';
      card.style.setProperty('--flip-duration', motion.turn + 'ms');
      // Let the newly mounted face lay out before starting the 3D flip.
      mountFace(card);
      if (shouldAnimate) await afterPaint();
      if (ticket !== revision) return;
      if (shouldAnimate) card.dataset.turning = '';
      const face = expose(card);
      const faceAt = shouldAnimate ? Math.round(motion.turn * .44) : 0;
      const soundAt = Math.max(0, faceAt - (motion.lead || 0));

      if (shouldAnimate) {
        cue(Math.round(motion.turn * .27), () => packSounds.vary('cards/flip', 3, 'card', tier === 'common' ? .60 : .41));
        cue(faceAt, () => {
          if (tier !== 'common') {
            card.dataset.glint = '';
            burst(effects, card, tier, motion);
            cue(1800, () => card.removeAttribute('data-glint'));
          }
        });
        cue(motion.turn - 65, () => packSounds.play('cards/place', 'card', .38));
      }
      cue(soundAt, () => packSounds.play('rarity/' + tier, 'rarity', motion.gain));

      await waitForAnimations(card.querySelector('[data-flip]'));
      if (ticket !== revision) return;
      card.removeAttribute('data-turning');
      unlockFace(face);
      delete panel.dataset.unveiling;
      setOpeningBusy(false);
      if (restoreFocus && document.activeElement === document.body) face.focus({ preventScroll: true });
      cue(Math.max(95, motion.cue + soundAt - (shouldAnimate ? motion.turn : 0) - 170),
        () => panel.removeAttribute('data-astral'));
      revealed++;
      const ownership = card.dataset.new === 'true' ? ' New to collection.' : '';
      const description = card.dataset.name + ' · ' + card.dataset.rarity + '.' + ownership + ' ';
      if (revealed === cards.length) {
        complete(description, false, Math.max(125, motion.cue + soundAt - (shouldAnimate ? motion.turn : 0) + 50));
      } else {
        status.textContent = description + revealed + ' of ' + cards.length + ' revealed.';
      }
    }

    async function showAll(skip, instant = document.hidden) {
      if (phase() === 'complete' || phase() === 'resetting' || (phase() === 'revealing-all' && !instant)
          || (!skip && shopBusy)) return;
      const moveFocus = [skipButton, allButton, ripButton, seal].includes(document.activeElement);
      const busyWithShop = shopBusy;
      const unseen = cards.filter(card => !card.hasAttribute('data-flipped'));
      const bestUnseen = unseen.reduce((best, card) => !best || tierOrder.indexOf(card.dataset.tier)
        > tierOrder.indexOf(best.dataset.tier) ? card : best, null);
      if (!busyWithShop) packSounds.unlock();
      cancelStage();
      const ticket = revision;
      setOpeningBusy(true);
      panel.dataset.phase = 'revealing-all';
      panel.dataset.skipTear = '';
      panel.dataset.skipReveal = '';
      wrapper.hidden = true;
      stack.hidden = true;
      hand.hidden = false;
      ripButton.hidden = true;
      allButton.hidden = true;
      skipButton.hidden = true;
      status.textContent = 'Revealing your cards.';
      if (!instant && !document.hidden) {
        const pendingArtwork = unseen.map(card => prepareArtwork(card, true))
          .filter(entry => entry && !entry.settled).map(entry => entry.ready);
        if (pendingArtwork.length) await boundedWait(pendingArtwork, 1200);
        if (ticket !== revision) return;
      }
      // A bulk reveal can otherwise decode artwork and fit every card in the
      // same frame. Mount the faces in small steps while keeping the result.
      for (const card of cards) {
        const alreadyFlipped = card.hasAttribute('data-flipped');
        unlockFace(expose(card));
        if (!alreadyFlipped && !instant && !document.hidden) {
          await new Promise(resolve => setTimeout(resolve, 16));
        }
        if (ticket !== revision) return;
      }
      if (!skip && !packSounds.reduced()) {
        void packSounds.play('cards/stack', 'card', .46);
      }
      let confirmationDelay = skip ? 80 : 190;
      if (!skip && bestUnseen && !busyWithShop) {
        const tier = bestUnseen.dataset.tier;
        const motion = rarities[tier] || rarities.common;
        cue(100, () => {
          packSounds.play('rarity/' + tier, 'rarity', motion.gain);
          if (!packSounds.reduced() && tier !== 'common') {
            bestUnseen.dataset.glint = '';
            burst(effects, bestUnseen, tier, motion);
            cue(1800, () => bestUnseen.removeAttribute('data-glint'));
          }
        });
        confirmationDelay = motion.cue + 140;
      }
      setOpeningBusy(false);
      complete('', moveFocus, confirmationDelay);
      if (busyWithShop) {
        timers.forEach(timer => clearTimeout(timer));
        timers.clear();
      }
    }

    cards.forEach((card, index) => {
      const fanPosition = (2 * index - cards.length + 1) / Math.max(1, cards.length - 1);
      card.style.setProperty('--deal-delay', index * 61 + 'ms');
      card.style.setProperty('--fan-angle', fanPosition * 2.3 + 'deg');
      card.style.setProperty('--fan-offset', Math.abs(fanPosition) * 6 + 'px');
      tiltResets.push(watchFoil(card, card.querySelector('[data-inspect]'),
        () => card.hasAttribute('data-flipped') && !openingBusy));
      card.querySelector('[data-reveal]').addEventListener('click', () => void reveal(card));
    });

    repeat.addEventListener('submit', event => {
      if (shopBusy || repeatButton.disabled || phase() !== 'complete') {
        event.preventDefault();
        return;
      }
      // Start the next pack in a fresh document so the old renderer/audio
      // scene is released. The normal POST/redirect flow keeps the
      // purchase key and authoritative result intact.
      cancelStage();
      shopBusy = true;
      setOpeningActivity(true);
      claimButton.setAttribute('aria-disabled', 'true');
      repeatButton.setAttribute('aria-disabled', 'true');
      status.textContent = 'Getting your next pack.';
    });

    const preferences = new AbortController();
    document.addEventListener('packmotionchange', () => {
      if (packSounds.reduced() && openingBusy && phase() !== 'sealed') showAll(true);
    }, { signal: preferences.signal });
    document.addEventListener('visibilitychange', () => {
      if (document.hidden && openingBusy) showAll(true);
      else if (!document.hidden) {
        rememberColumns(cards.filter(card => !card.style.gridTemplateColumns && card.querySelector('.trading-card')));
      }
    }, { signal: preferences.signal });
    window.addEventListener('pagehide', () => {
      if (openingBusy) void showAll(true, true);
      cancelStage();
    }, { signal: preferences.signal });
    watchTearStrip(seal, wrapper, grip, rip);
    ripButton.addEventListener('click', () => void rip());
    skipButton.addEventListener('click', () => showAll(true));
    allButton.addEventListener('click', () => showAll(false));
    packSounds.preload([...new Set(cards.map(card => 'rarity/' + card.dataset.tier))]);
    setOpeningActivity(true);
    stage.hidden = false;
    panel.querySelector('[data-controls]').hidden = false;
    status.textContent = 'Drag across the seal or press Rip Open.';
    ripButton.focus({ preventScroll: true });
    panel.scrollIntoView({ block: 'start', behavior: 'instant' });
    void warmArtwork();
  }

  const panel = document.querySelector('#pack-opening');
  if (panel) setUpOpening(panel);
})();
