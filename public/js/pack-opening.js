(() => {
  const rarities = {
    common: { turn: 390, cue: 220, gain: .50 },
    rare: { turn: 440, cue: 400, gain: .53 },
    'super-rare': { turn: 520, cue: 620, gain: .57 },
    'ultra-rare': { turn: 610, cue: 930, gain: .61, rings: 1 },
    'secret-rare': { turn: 700, cue: 1230, gain: .64, rings: 1, sparks: 4 },
    'ultimate-rare': { turn: 850, cue: 1490, gain: .67, rings: 1, sparks: 5 },
    'astral-rare': { turn: 1290, cue: 2240, gain: .70, rings: 2, sparks: 9, lead: 190 }
  };
  const tierOrder = Object.keys(rarities);
  const claimForm = document.querySelector('[data-claim-coins]');
  const claimButton = claimForm.querySelector('button');
  const wallet = document.querySelector('.wallet');
  const walletNumber = wallet.querySelector('strong');
  let shopBusy = false;
  let openingBusy = false;

  const packAudio = ['foil', 'card', 'rarity', 'confirmation'];
  const waitForAnimations = (...elements) => Promise.allSettled(elements.flatMap(element =>
    element.getAnimations().map(animation => animation.finished)));

  function isAlreadyClaimed() {
    return claimForm.dataset.alreadyClaimed === 'true';
  }

  function setOpeningBusy(busy) {
    openingBusy = busy;
    const disabled = busy || shopBusy || isAlreadyClaimed();
    claimButton.disabled = isAlreadyClaimed();
    claimButton.setAttribute('aria-disabled', String(disabled));
  }

  let countdownTimer;
  function startDailyCountdown(targetIso) {
    if (countdownTimer) clearInterval(countdownTimer);
    if (!targetIso) return;
    const el = claimButton.querySelector('[data-daily-countdown]');
    if (!el) return;
    const targetMs = Date.parse(targetIso);
    if (Number.isNaN(targetMs)) return;
    const render = () => {
      const remaining = Math.max(0, Math.floor((targetMs - Date.now()) / 1000));
      if (remaining === 0) {
        el.textContent = 'Ready — refresh';
        clearInterval(countdownTimer);
        return;
      }
      const h = String(Math.floor(remaining / 3600)).padStart(2, '0');
      const m = String(Math.floor((remaining % 3600) / 60)).padStart(2, '0');
      const s = String(remaining % 60).padStart(2, '0');
      el.textContent = `${h}:${m}:${s} UTC`;
    };
    render();
    countdownTimer = setInterval(render, 1000);
  }
  if (isAlreadyClaimed()) startDailyCountdown(claimForm.dataset.nextClaim);

  function watchFoil(surface, foil, isActive) {
    const reset = () => {
      foil.removeAttribute('data-reflecting');
      for (const property of ['--inspect-x', '--inspect-y', '--light-x', '--light-y']) {
        foil.style.removeProperty(property);
      }
    };
    surface.addEventListener('pointermove', event => {
      if (event.pointerType === 'touch' || packSounds.reduced() || !isActive()) return;
      const { left, top, width, height } = surface.getBoundingClientRect();
      const x = Math.min(1, Math.max(0, (event.clientX - left) / width));
      const y = Math.min(1, Math.max(0, (event.clientY - top) / height));
      foil.setAttribute('data-reflecting', '');
      foil.style.setProperty('--inspect-x', ((.5 - y) * 10) + 'deg');
      foil.style.setProperty('--inspect-y', ((x - .5) * 12) + 'deg');
      foil.style.setProperty('--light-x', (x * 100) + '%');
      foil.style.setProperty('--light-y', (y * 100) + '%');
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
      gesture = { pointer: event.pointerId, x: event.clientX, width: seal.offsetWidth, ready: false };
      ignoreClick = false;
      seal.setPointerCapture(event.pointerId);
    });

    function clearGesture(event) {
      if (gesture?.pointer !== event.pointerId) return;
      const finish = event.type === 'pointerup' && gesture.ready;
      if (event.type === 'pointerup' && event.pointerType !== 'mouse') packSounds.unlock();
      gesture = undefined;
      wrapper.removeAttribute('data-gripped');
      seal.style.removeProperty('--tear-progress');
      seal.style.removeProperty('--tear-from');
      if (finish) void rip(true);
    }

    seal.addEventListener('pointermove', event => {
      if (gesture?.pointer !== event.pointerId) return;
      const distance = event.clientX - gesture.x;
      const progress = Math.abs(distance) / (gesture.width * .57);
      if (Math.abs(distance) > 8) ignoreClick = true;
      seal.style.setProperty('--tear-progress', Math.min(1, progress) * 100 + '%');
      seal.style.setProperty('--tear-from', distance < 0 ? 'right' : 'left');
      gesture.ready ||= progress >= 1;
      if (gesture.ready && event.pointerType === 'mouse') {
        clearGesture(event);
        rip(true);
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

  async function submitShopForm(form, allowErrorStatuses = false) {
    const response = await fetch(form.action, {
      method: 'POST',
      body: new URLSearchParams(new FormData(form))
    });
    if (!response.ok && !(allowErrorStatuses && [400, 403, 429].includes(response.status))) {
      throw new Error('Shop response failed (' + response.status + ')');
    }
    const page = new DOMParser().parseFromString(await response.text(), 'text/html');
    if (response.redirected && page.querySelector('.auth-form')) {
      window.location.assign(response.url);
      return null;
    }
    return page;
  }

  async function showCoins(balance) {
    packSounds.stop(...packAudio);
    if (packSounds.reduced() || document.hidden || !claimButton.animate) {
      walletNumber.textContent = balance;
      void packSounds.play('coins/settle', 'coins', .44);
      return;
    }
    const start = Number(walletNumber.textContent);
    const origin = claimButton.querySelector('.reward-coin').getBoundingClientRect();
    const target = wallet.getBoundingClientRect();
    const layer = document.createElement('div');
    layer.className = 'reward-flight';
    layer.setAttribute('aria-hidden', 'true');
    document.body.append(layer);
    const animations = [];
    const count = 5;
    const flightDuration = 470;
    const launchDelay = 16;
    const flightStep = 22;
    const launchStep = 48;
    const firstArrival = flightDuration + launchDelay;
    const lastArrival = firstArrival + (count - 1) * (flightStep + launchStep);
    const endX = Math.min(innerWidth - 18, Math.max(18, target.left + target.width / 2));
    const endY = Math.min(innerHeight - 22, Math.max(24, target.top + target.height / 2));
    const cancel = () => animations.forEach(animation => animation.cancel());
    const abort = new AbortController();
    const options = { signal: abort.signal };
    window.addEventListener('pagehide', cancel, options);
    document.addEventListener('packmotionchange', () => { if (packSounds.reduced()) cancel(); }, options);
    document.addEventListener('visibilitychange', () => { if (document.hidden) cancel(); }, options);
    claimButton.classList.add('claim-confirmed');
    void packSounds.play('coins/movement', 'coins', .59);

    let frame;
    function countBalance() {
      const elapsed = animations[0].currentTime ?? 0;
      const progress = Math.max(0, Math.min(1, (elapsed - firstArrival) / (lastArrival - firstArrival)));
      const amount = String(Math.round(start + (balance - start) * progress));
      if (walletNumber.textContent !== amount) walletNumber.textContent = amount;
      if (progress < 1) frame = requestAnimationFrame(countBalance);
    }

    try {
      const flights = Array.from({ length: count }, (_, index) => {
        const coin = claimButton.querySelector('.reward-coin').cloneNode(true);
        layer.append(coin);
        const x = origin.left + origin.width / 2;
        const y = origin.top + origin.height / 2;
        const fan = (index - 2) * 15;
        const arc = 29 + Math.abs(fan) * .62;
        const bend = Math.max(15, y - arc);
        const spin = index % 2 === 0 ? 1 : -1;
        const pose = (left, top, turn, scale) =>
          'translate3d(' + (left - 15) + 'px,' + (top - 15) + 'px,0) rotateY(' + turn * spin + 'deg) rotateZ('
          + fan * .8 + 'deg) scale(' + scale + ')';
        const animation = coin.animate([
          { transform: pose(x, y, 0, .55), opacity: 0, easing: 'cubic-bezier(.15,.6,.3,1)' },
          { transform: pose(x + fan, bend, 175, 1), opacity: 1, offset: .28, easing: 'cubic-bezier(.5,.03,.68,.42)' },
          { transform: pose(endX + fan * .25, endY - 5, 355, .7), opacity: 1, offset: .92 },
          { transform: pose(endX, endY, 385, .42), opacity: 0 }
        ], { duration: flightDuration + index * flightStep, delay: launchDelay + index * launchStep, fill: 'both' });
        animations.push(animation);
        return animation.finished.then(() => {
          packSounds.vary('coins/contact', 4, 'coins', .49);
        });
      });
      frame = requestAnimationFrame(countBalance);
      await Promise.allSettled(flights);
      if (animations.every(animation => animation.playState === 'finished')) {
        void packSounds.play('coins/settle', 'coins', .58);
        wallet.animate([
          { transform: 'scale(1)' }, { transform: 'scale(1.065)', offset: .31 }, { transform: 'scale(1)' }
        ], { duration: 260, easing: 'ease-out' });
      }
    } finally {
      cancelAnimationFrame(frame);
      cancel();
      abort.abort();
      layer.remove();
      claimButton.classList.remove('claim-confirmed');
      walletNumber.textContent = String(balance);
    }
  }

  claimForm.addEventListener('submit', async event => {
    event.preventDefault();
    if (shopBusy || openingBusy || isAlreadyClaimed()) return;
    packSounds.unlock();
    shopBusy = true;
    claimButton.disabled = true;
    claimButton.setAttribute('aria-disabled', 'true');
    const messageArea = document.querySelector('[data-pack-messages]');
    try {
      const page = await submitShopForm(claimForm, true);
      if (!page) return;
      const messages = page.querySelector('[data-pack-messages] .messages');
      const confirmation = page.querySelector('[data-claim-coins]');
      if (!messages || !confirmation) throw new Error('Missing coin claim confirmation');
      const claimed = confirmation.dataset.coinsClaimed === 'true';
      const alreadyClaimed = confirmation.dataset.alreadyClaimed === 'true';
      const balance = updateShop(page, !claimed);
      messageArea.replaceChildren(messages);

      // Sync daily claim state & countdown badge immediately.
      claimForm.dataset.alreadyClaimed = String(alreadyClaimed);
      claimForm.dataset.nextClaim = confirmation.dataset.nextClaim || '';
      const nextButton = confirmation.querySelector('button');
      if (nextButton && alreadyClaimed) {
        claimButton.className = nextButton.className;
        claimButton.replaceChildren(...nextButton.childNodes);
        claimButton.disabled = true;
        claimButton.setAttribute('aria-disabled', 'true');
        startDailyCountdown(claimForm.dataset.nextClaim);
      }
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
    }
  });

  function setUpOpening(panel) {
    const stage = panel.querySelector('[data-stage]');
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
    const error = panel.querySelector('[data-error]');
    const history = panel.querySelector('[data-history]');
    const cards = Array.from(hand.querySelectorAll('[data-card]'));
    const timers = new Set();
    let revision = 0;
    let revealed = 0;

    const phase = () => panel.dataset.phase;
    const resetTilt = watchFoil(wrapper, panel.querySelector('[data-wrapper-tilt]'),
      () => phase() === 'sealed' && !wrapper.hasAttribute('data-gripped'));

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
      effects.replaceChildren();
      panel.removeAttribute('data-astral');
      panel.removeAttribute('data-unveiling');
      for (const card of cards) card.removeAttribute('data-glint');
    }

    function grip() {
      if (phase() !== 'sealed' || shopBusy) return false;
      packSounds.unlock();
      wrapper.dataset.gripped = '';
      packSounds.vary('packs/rustle', 3, 'foil', .53);
      return true;
    }

    async function rip(gripped = false) {
      if (phase() !== 'sealed' || shopBusy) return;
      packSounds.unlock();
      cancelStage(gripped);
      const ticket = revision;
      const focusWasOnSeal = [ripButton, seal].includes(document.activeElement);
      setOpeningBusy(true);
      panel.dataset.phase = 'tearing';
      ripButton.hidden = true;
      seal.hidden = true;
      wrapper.removeAttribute('data-gripped');
      resetTilt();
      status.textContent = 'Opening your pack…';
      const animated = !packSounds.reduced();

      if (animated) {
        stack.hidden = false;
        if (!gripped) packSounds.vary('packs/rustle', 3, 'foil', .43);
        cue(103, () => packSounds.play('packs/tear', 'foil', .70));
        cue(346, () => packSounds.play('packs/separate', 'foil', .53));
        cue(435, () => packSounds.play('packs/shimmer', 'foil', .34));
        await waitForAnimations(panel.querySelector('[data-strip]'), panel.querySelector('[data-wrapper-body]'));
      } else {
        void packSounds.play('packs/tear', 'foil', .62);
      }
      if (ticket !== revision) return;

      panel.dataset.phase = 'dealing';
      wrapper.hidden = true;
      stack.hidden = true;
      hand.hidden = false;
      if (animated && !packSounds.reduced()) {
        packSounds.vary('cards/slide', 3, 'card', .62);
        cue(205, () => packSounds.vary('cards/slide', 3, 'card', .51));
        cue(455, () => packSounds.play('cards/stack', 'card', .52));
        await waitForAnimations(...cards);
      }
      if (ticket !== revision) return;

      panel.dataset.phase = 'revealing';
      allButton.hidden = false;
      status.textContent = '0 of ' + cards.length + ' revealed. Choose a card or reveal all.';
      setOpeningBusy(false);
      if (focusWasOnSeal && document.activeElement === document.body) {
        cards[0].querySelector('[data-reveal]').focus({ preventScroll: true });
      }
    }

    function expose(card) {
      const face = card.querySelector('[data-face]');
      if (!card.hasAttribute('data-flipped')) {
        face.append(face.querySelector('template').content.cloneNode(true));
        if (document.documentElement.classList.contains('card-inspection-ready')) {
          face.querySelectorAll('[data-inspect-card]').forEach(button => { button.hidden = false; });
        }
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
      if (phase() !== 'revealing' || openingBusy || shopBusy || card.hasAttribute('data-flipped')) return;
      packSounds.unlock();
      cancelStage();
      const ticket = revision;
      const shouldAnimate = !packSounds.reduced();
      const tier = card.dataset.tier;
      const motion = rarities[tier];
      const hit = card.querySelector('[data-reveal]');
      const restoreFocus = document.activeElement === hit;
      setOpeningBusy(true);
      panel.dataset.unveiling = '';
      if (shouldAnimate && tier === 'astral-rare') panel.dataset.astral = '';
      card.style.setProperty('--flip-duration', motion.turn + 'ms');
      const face = expose(card);
      const faceAt = shouldAnimate ? Math.round(motion.turn * .44) : 0;
      const soundAt = Math.max(0, faceAt - (motion.lead || 0));

      if (shouldAnimate) {
        cue(Math.round(motion.turn * .27), () => packSounds.vary('cards/flip', 3, 'card', .52));
        cue(faceAt, () => {
          if (tier !== 'common') {
            card.dataset.glint = '';
            burst(effects, card, tier, motion);
          }
        });
        cue(motion.turn - 65, () => packSounds.play('cards/place', 'card', .43));
      }
      cue(soundAt, () => packSounds.play('rarity/' + tier, 'rarity', motion.gain));

      await waitForAnimations(card.querySelector('[data-flip]'));
      if (ticket !== revision) return;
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

    function showAll(skip) {
      if (phase() === 'complete' || phase() === 'resetting' || (!skip && shopBusy)) return;
      const moveFocus = [skipButton, allButton, ripButton, seal].includes(document.activeElement);
      const busyWithShop = shopBusy;
      if (!busyWithShop) packSounds.unlock();
      cancelStage();
      setOpeningBusy(false);
      panel.dataset.skipTear = '';
      panel.dataset.skipReveal = '';
      wrapper.hidden = true;
      stack.hidden = true;
      hand.hidden = false;
      ripButton.hidden = true;
      cards.forEach(card => unlockFace(expose(card)));
      if (!skip && !packSounds.reduced()) {
        hand.animate([{ opacity: .74, transform: 'translateY(5px)' }, { opacity: 1, transform: 'none' }],
          { duration: 190, easing: 'ease-out' });
        void packSounds.play('cards/stack', 'card', .46);
      }
      complete('', moveFocus, skip ? 80 : 190);
      if (busyWithShop) {
        timers.forEach(timer => clearTimeout(timer));
        timers.clear();
      }
    }

    cards.forEach((card, index) => {
      const fanPosition = (2 * index - cards.length + 1) / Math.max(1, cards.length - 1);
      card.style.setProperty('--deal-delay', index * 49 + 'ms');
      card.style.setProperty('--deal-offset', -fanPosition * 44 + 'px');
      card.style.setProperty('--fan-angle', fanPosition * 2.3 + 'deg');
      card.style.setProperty('--fan-offset', Math.abs(fanPosition) * 6 + 'px');
      watchFoil(card, card.querySelector('[data-inspect]'),
        () => card.hasAttribute('data-flipped') && !openingBusy);
      card.querySelector('[data-reveal]').addEventListener('click', () => void reveal(card));
    });

    repeat.addEventListener('submit', async event => {
      event.preventDefault();
      if (shopBusy || repeatButton.disabled || phase() !== 'complete') return;
      packSounds.unlock();
      cancelStage();
      shopBusy = true;
      claimButton.setAttribute('aria-disabled', 'true');
      repeatButton.setAttribute('aria-disabled', 'true');
      error.textContent = '';
      status.textContent = 'Getting your next pack…';

      try {
        const page = await submitShopForm(repeat);
        if (!page) return;
        const balance = updateShop(page);
        const nextPanel = page.querySelector('#pack-opening');
        if (!nextPanel) {
          const message = page.querySelector('.messages [role="alert"]');
          if (!message) throw new Error('Pack response did not include cards');
          error.textContent = message.textContent;
          repeatButton.disabled = balance < Number(repeatButton.dataset.price);
          status.textContent = 'All ' + cards.length + ' cards were added to your collection.';
          if (repeatButton.disabled) browse.focus({ preventScroll: true });
          return;
        }

        panel.dataset.phase = 'resetting';
        await waitForAnimations(hand);
        preferences.abort();
        panel.replaceWith(nextPanel);
        setUpOpening(nextPanel);
      } catch {
        repeatButton.disabled = true;
        status.textContent = 'All ' + cards.length + ' cards were added to your collection.';
        error.textContent = 'Could not confirm the next purchase. Check your opening history before buying again.';
        history.hidden = false;
        history.focus({ preventScroll: true });
      } finally {
        shopBusy = false;
        setOpeningBusy(false);
        repeatButton.removeAttribute('aria-disabled');
      }
    });

    const preferences = new AbortController();
    document.addEventListener('packmotionchange', () => {
      if (packSounds.reduced() && openingBusy && phase() !== 'sealed') showAll(true);
    }, { signal: preferences.signal });
    document.addEventListener('visibilitychange', () => {
      if (document.hidden && openingBusy) showAll(true);
    }, { signal: preferences.signal });
    window.addEventListener('pagehide', () => {
      if (openingBusy) showAll(true);
      cancelStage();
    }, { signal: preferences.signal });
    watchTearStrip(seal, wrapper, grip, rip);
    ripButton.addEventListener('click', () => void rip());
    skipButton.addEventListener('click', () => showAll(true));
    allButton.addEventListener('click', () => showAll(false));
    packSounds.preload([...new Set(cards.map(card => 'rarity/' + card.dataset.tier))]);
    stage.hidden = false;
    panel.querySelector('[data-controls]').hidden = false;
    status.textContent = 'Drag across the seal or press Rip Open.';
    ripButton.focus({ preventScroll: true });
    panel.scrollIntoView({ block: 'start', behavior: 'instant' });
  }

  const panel = document.querySelector('#pack-opening');
  if (panel) setUpOpening(panel);
})();
