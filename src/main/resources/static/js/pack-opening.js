(() => {
  const reducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)');
  const revealMotion = {
    common: { duration: 460, beat: 195, particles: 3 },
    rare: { duration: 520, beat: 220, particles: 7 },
    'super-rare': { duration: 620, beat: 260, particles: 11 },
    'ultra-rare': { duration: 760, beat: 330, particles: 17, rings: 1 },
    'secret-rare': { duration: 880, beat: 380, particles: 24, rings: 2 },
    'ultimate-rare': { duration: 980, beat: 420, particles: 30, rings: 3 },
    'astral-rare': { duration: 1120, beat: 480, particles: 38, rings: 4 },
    tear: { particles: 27 }
  };
  let shopBusy = false;

  function finishAnimations(...elements) {
    const animations = elements.flatMap(element => element.getAnimations());
    return Promise.allSettled(animations.map(animation => animation.finished));
  }

  function watchFoil(surface, foil, isActive) {
    const properties = ['--inspect-x', '--inspect-y', '--light-x', '--light-y'];
    const reset = () => properties.forEach(property => foil.style.removeProperty(property));
    surface.addEventListener('pointermove', event => {
      if (event.pointerType === 'touch' || reducedMotion.matches || !isActive()) return;
      const { left, top, width, height } = surface.getBoundingClientRect();
      const x = Math.min(1, Math.max(0, (event.clientX - left) / width));
      const y = Math.min(1, Math.max(0, (event.clientY - top) / height));
      foil.style.setProperty('--inspect-x', `${(.5 - y) * 20}deg`);
      foil.style.setProperty('--inspect-y', `${(x - .5) * 27}deg`);
      foil.style.setProperty('--light-x', `${x * 100}%`);
      foil.style.setProperty('--light-y', `${y * 100}%`);
    });
    surface.addEventListener('pointerleave', reset);
    surface.addEventListener('pointercancel', reset);
    return reset;
  }

  function watchTearStrip(seal, rip) {
    let gesture;
    let ignoreClick = false;

    seal.addEventListener('pointerdown', event => {
      if (!event.isPrimary || event.button !== 0) return;
      packSounds.unlock();
      if (event.pointerType !== 'mouse') window.addEventListener('pointerup', packSounds.unlock, { once: true });
      gesture = { pointer: event.pointerId, x: event.clientX, width: seal.offsetWidth };
      ignoreClick = false;
      seal.setPointerCapture(event.pointerId);
    });

    function clearGesture(event) {
      if (gesture?.pointer !== event.pointerId) return;
      gesture = undefined;
      seal.style.removeProperty('--tear-progress');
      seal.style.removeProperty('--tear-from');
    }

    seal.addEventListener('pointermove', event => {
      if (gesture?.pointer !== event.pointerId) return;
      const distance = event.clientX - gesture.x;
      const progress = Math.abs(distance) / (gesture.width * .57);
      if (Math.abs(distance) > 8) ignoreClick = true;
      seal.style.setProperty('--tear-progress', `${Math.min(1, progress) * 100}%`);
      seal.style.setProperty('--tear-from', distance < 0 ? 'right' : 'left');
      if (progress >= 1) {
        clearGesture(event);
        void rip();
      }
    });

    seal.addEventListener('lostpointercapture', clearGesture);
    seal.addEventListener('pointercancel', clearGesture);
    seal.addEventListener('click', event => {
      if (!ignoreClick || event.detail === 0) void rip();
    });
  }

  function burst(layer, target, tier) {
    const bounds = layer.getBoundingClientRect();
    const origin = target.getBoundingClientRect();
    const flash = document.createElement('div');
    flash.className = `opening-burst ${tier}`;
    flash.style.setProperty('--burst-x', `${origin.left + origin.width / 2 - bounds.left}px`);
    flash.style.setProperty('--burst-y', `${origin.top + origin.height / 2 - bounds.top}px`);

    const ring = document.createElement('span');
    ring.className = 'opening-ring';
    flash.append(ring);

    const motion = revealMotion[tier];
    for (let index = 0; index < (motion.rings || 0); index++) {
      const halo = document.createElement('span');
      halo.className = 'opening-halo';
      halo.style.setProperty('--halo-delay', `${index * 65}ms`);
      halo.style.setProperty('--halo-angle', `${index * 47}deg`);
      flash.append(halo);
    }

    const count = motion.particles;
    const radius = 65 + 3 * count;
    const duration = 620 + (motion.rings || 0) * 135;
    for (let index = 0; index < count; index++) {
      const angle = ((index + Math.random()) / count) * 2 * Math.PI;
      const distance = radius * (.48 + Math.random() * .52);
      const spark = document.createElement('i');
      spark.className = 'opening-spark';
      spark.style.setProperty('--spark-x', `${Math.cos(angle) * distance}px`);
      spark.style.setProperty('--spark-y', `${Math.sin(angle) * distance}px`);
      spark.style.setProperty('--spark-size', `${2 + Math.random() * 5}px`);
      spark.style.setProperty('--spark-time', `${duration * (.55 + Math.random() * .45)}ms`);
      spark.style.setProperty('--spark-delay', `${Math.random() * 105}ms`);
      flash.append(spark);
    }

    layer.append(flash);
    finishAnimations(...flash.children).then(() => flash.remove());
  }

  function shake(scene, intensity) {
    scene.animate([
      { transform: 'none' },
      { transform: `translate(${-intensity}px, 2px)`, offset: .15 },
      { transform: `translate(${intensity}px, -3px)`, offset: .32 },
      { transform: `translate(${-intensity * .55}px, 2px)`, offset: .5 },
      { transform: `translate(${intensity * .27}px, -1px)`, offset: .7 },
      { transform: 'none' }
    ], { duration: 430, easing: 'ease-out' });
  }

  function updateShop(page) {
    const balance = page.querySelector('.wallet strong').textContent;
    document.querySelector('.wallet strong').textContent = balance;

    const incomingForms = Array.from(page.querySelectorAll('[data-pack-purchase]'));
    document.querySelectorAll('[data-pack-purchase]').forEach(form => {
      const action = form.getAttribute('action');
      const next = incomingForms.find(candidate => candidate.getAttribute('action') === action);
      const button = form.querySelector('button');
      if (next) {
        const nextButton = next.querySelector('button');
        form.elements.purchaseKey.value = next.elements.purchaseKey.value;
        button.disabled = nextButton.disabled || form.hasAttribute('data-submitted');
        button.replaceChildren(...nextButton.childNodes);
      } else {
        button.disabled = true;
        button.textContent = 'Unavailable';
      }
    });
    return Number(balance);
  }

  async function submitShopForm(form) {
    const response = await fetch(form.action, {
      method: 'POST',
      body: new URLSearchParams(new FormData(form))
    });
    if (!response.ok) throw new Error(`Shop response failed (${response.status})`);
    const page = new DOMParser().parseFromString(await response.text(), 'text/html');
    if (response.redirected && page.querySelector('.auth-form')) {
      window.location.assign(response.url);
      return null;
    }
    return page;
  }

  const claimForm = document.querySelector('[data-claim-coins]');
  if (claimForm) {
    const messageArea = document.querySelector('[data-pack-messages]');
    const claimButton = claimForm.querySelector('button');
    claimForm.addEventListener('submit', async event => {
      event.preventDefault();
      if (shopBusy) return;
      packSounds.unlock();
      shopBusy = true;
      claimButton.setAttribute('aria-disabled', 'true');

      try {
        const page = await submitShopForm(claimForm);
        if (!page) return;
        const messages = page.querySelector('[data-pack-messages] .messages');
        const confirmation = page.querySelector('[data-claim-coins]');
        if (!messages || !confirmation) throw new Error('Missing coin claim confirmation');
        const balance = updateShop(page);
        messageArea.replaceChildren(messages);
        if (confirmation.dataset.coinsClaimed !== 'true') return;
        packSounds.playCoins();

        const panel = document.querySelector('#pack-opening');
        const repeatButton = panel?.querySelector('[data-repeat] button');
        if (repeatButton?.disabled && balance >= Number(repeatButton.dataset.price)
            && panel.querySelector('[data-history]').hidden) {
          repeatButton.disabled = false;
          const status = panel.querySelector('[data-status]');
          status.textContent = status.textContent.replace(' You need more coins to buy another pack.', '');
        }
        if (!reducedMotion.matches) {
          document.querySelector('.wallet').animate([
            { transform: 'scale(1)' },
            { transform: 'scale(1.1)', color: '#ffda85' },
            { transform: 'scale(1)' }
          ], { duration: 470, easing: 'ease-out' });
        }
      } catch {
        const error = document.createElement('p');
        error.className = 'notice error';
        error.setAttribute('role', 'alert');
        error.textContent = 'Couldn’t confirm the claim. Refresh the shop to check your balance.';
        messageArea.replaceChildren(error);
      } finally {
        shopBusy = false;
        claimButton.removeAttribute('aria-disabled');
      }
    });
  }

  document.addEventListener('submit', event => {
    if (shopBusy && event.target.matches('[data-pack-purchase]')) event.preventDefault();
  }, { capture: true });

  function setUpOpening(panel) {
    const stage = panel.querySelector('[data-stage]');
    const scene = panel.querySelector('[data-scene]');
    const wrapper = panel.querySelector('[data-wrapper]');
    const seal = panel.querySelector('[data-seal]');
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

    let revealed = 0;
    let revealingAll = false;
    const resetTilt = watchFoil(wrapper, panel.querySelector('[data-wrapper-tilt]'),
      () => panel.dataset.phase === 'sealed' && !seal.matches(':active'));

    async function rip(skip = false) {
      if (panel.dataset.phase !== 'sealed') return;
      const focusOnPack = [ripButton, seal, skipButton].includes(document.activeElement);
      if (skip) panel.dataset.skipTear = '';
      panel.dataset.phase = 'tearing';
      status.textContent = 'Opening your pack…';
      resetTilt();
      if (!skip) packSounds.playRip();
      if (!skip && !reducedMotion.matches) {
        burst(effects, seal, 'tear');
        shake(scene, 5);
      }
      ripButton.hidden = true;
      skipButton.hidden = true;
      seal.hidden = true;
      await finishAnimations(panel.querySelector('[data-strip]'), panel.querySelector('[data-wrapper-body]'));
      wrapper.hidden = true;
      hand.hidden = false;
      await finishAnimations(...cards);
      panel.dataset.phase = 'revealing';
      status.textContent = `0 of ${cards.length} revealed. Choose a card or reveal all.`;
      allButton.hidden = false;
      if (focusOnPack && document.activeElement === document.body) {
        cards[0].querySelector('[data-reveal]').focus({ preventScroll: true });
      }
    }

    async function reveal(card, announce, soundDelay = 0) {
      if (card.hasAttribute('data-flipped')) return;
      const hit = card.querySelector('[data-reveal]');
      const face = card.querySelector('[data-face]');
      const motion = revealMotion[card.dataset.tier];
      const animate = announce && !reducedMotion.matches;
      const restoreFocus = document.activeElement === hit;
      face.append(face.querySelector('template').content.cloneNode(true));
      card.style.setProperty('--flip-duration', `${motion.duration}ms`);
      card.dataset.flipped = '';
      hit.hidden = true;
      packSounds.playReveal(card.dataset.tier, soundDelay, animate ? motion.beat / 1000 : .11);

      const flip = card.querySelector('[data-flip]');
      let effectTimer;
      if (animate) {
        effectTimer = window.setTimeout(() => {
          if (reducedMotion.matches) return;
          const tier = card.dataset.tier;
          burst(effects, card, tier);
          if (tier === 'astral-rare') shake(scene, 6);
        }, motion.beat);
      }
      await finishAnimations(flip);
      window.clearTimeout(effectTimer);
      face.inert = false;
      face.removeAttribute('aria-hidden');
      if (restoreFocus && document.activeElement === document.body) face.focus({ preventScroll: true });

      revealed++;
      const ownership = card.dataset.new === 'true' ? ' New to collection.' : '';
      if (announce) {
        status.textContent = `${card.dataset.name} · ${card.dataset.rarity}.${ownership} ${revealed} of ${cards.length} revealed.`;
      }
      if (revealed === cards.length) {
        const focusOnAll = document.activeElement === allButton;
        panel.dataset.phase = 'complete';
        allButton.hidden = true;
        repeat.hidden = false;
        browse.hidden = false;
        results.hidden = false;
        const summary = `All ${cards.length} cards added. ${results.querySelector('p').textContent}.`;
        status.textContent = (announce ? `${card.dataset.name} · ${card.dataset.rarity}.${ownership} ` : '') + summary
          + (repeatButton.disabled ? ' You need more coins to buy another pack.' : '');
        if (focusOnAll) (repeatButton.disabled ? browse : repeatButton).focus({ preventScroll: true });
      }
    }

    allButton.addEventListener('click', async () => {
      if (revealingAll || panel.dataset.phase !== 'revealing') return;
      revealingAll = true;
      allButton.setAttribute('aria-disabled', 'true');
      packSounds.unlock();
      const remaining = cards.filter(card => !card.hasAttribute('data-flipped'));
      panel.dataset.skipReveal = '';
      await Promise.all(remaining.map((card, index) => reveal(card, false, index * .11)));
    });

    cards.forEach((card, index) => {
      card.style.setProperty('--deal-delay', `${index * 52}ms`);
      const fanPosition = (2 * index - cards.length + 1) / Math.max(1, cards.length - 1);
      card.style.setProperty('--fan-angle', `${fanPosition * 3.5}deg`);
      card.style.setProperty('--fan-offset', `${Math.abs(fanPosition) * 9}px`);
      watchFoil(card, card.querySelector('[data-inspect]'), () => card.hasAttribute('data-flipped'));
      card.querySelector('[data-reveal]').addEventListener('click', () => {
        if (panel.dataset.phase === 'revealing' && !revealingAll) void reveal(card, true);
      });
    });

    repeat.addEventListener('submit', async event => {
      event.preventDefault();
      if (shopBusy || repeatButton.disabled) return;
      shopBusy = true;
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
          status.textContent = `All ${cards.length} cards were added to your collection.`;
          if (repeatButton.disabled) browse.focus({ preventScroll: true });
          return;
        }

        panel.dataset.phase = 'resetting';
        await finishAnimations(hand);
        panel.replaceWith(nextPanel);
        setUpOpening(nextPanel);
      } catch {
        repeatButton.disabled = true;
        status.textContent = `All ${cards.length} cards were added to your collection.`;
        error.textContent = 'We couldn’t confirm the next purchase. Check your opening history before buying again.';
        history.hidden = false;
        history.focus({ preventScroll: true });
      } finally {
        shopBusy = false;
        repeatButton.removeAttribute('aria-disabled');
      }
    });

    watchTearStrip(seal, rip);
    ripButton.addEventListener('click', () => void rip());
    skipButton.addEventListener('click', () => void rip(true));
    stage.hidden = false;
    panel.querySelector('[data-controls]').hidden = false;
    status.textContent = 'Drag across the seal or press Rip Open.';
    ripButton.focus({ preventScroll: true });
    panel.scrollIntoView({ block: 'start', behavior: 'instant' });
  }

  const panel = document.querySelector('#pack-opening');
  if (panel) setUpOpening(panel);
})();
