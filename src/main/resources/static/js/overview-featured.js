(() => {
  const showcase = document.querySelector('[data-featured-showcase]');
  const viewport = showcase?.querySelector('[data-featured-viewport]');
  const track = viewport?.querySelector('[data-featured-track]');
  const original = track?.querySelector('[data-featured-original]');
  if (!original || original.children.length < 2 || !track.animate) return;

  const motion = matchMedia('(prefers-reduced-motion: reduce)');
  const speed = 43; // Visual pixels per second, regardless of the number of cards.
  let animation;
  let duration = 0;
  let manual = false;
  let hovering = false;
  let touching = false;
  let inspecting = false;
  let onscreen = true;
  let lastWidth = 0;
  let lastDistance = 0;

  function updatePlayback() {
    if (!animation) return;
    if (manual || hovering || touching || inspecting || !onscreen || document.hidden) animation.pause();
    else animation.play();
  }

  function rebuild() {
    const width = viewport.clientWidth;
    const distance = original.getBoundingClientRect().width;
    if (!width || !distance) return;
    const progress = animation ? (Number(animation.currentTime || 0) % duration) / duration
      : viewport.scrollLeft / distance;
    animation?.cancel();
    animation = undefined;
    track.querySelectorAll('[data-featured-copy]').forEach(copy => copy.remove());
    viewport.classList.remove('is-moving');
    lastWidth = width;
    lastDistance = distance;
    if (motion.matches || manual) {
      viewport.scrollLeft = progress * distance;
      updatePlayback();
      return;
    }

    // Each group includes its trailing gap, so the next copy replaces it pixel for pixel.
    const copies = Math.max(1, Math.ceil(width / distance));
    for (let index = 0; index < copies; index++) {
      const copy = original.cloneNode(true);
      copy.removeAttribute('data-featured-original');
      copy.setAttribute('data-featured-copy', '');
      copy.setAttribute('aria-hidden', 'true');
      // Copies are still inspectable by pointer, but keyboard and screen readers see each card only once.
      copy.querySelectorAll('button, a, input, select, textarea, [tabindex]').forEach(control => control.tabIndex = -1);
      track.append(copy);
    }
    viewport.scrollLeft = 0;
    viewport.classList.add('is-moving');
    duration = distance / speed * 1000;
    animation = track.animate([
      {transform: 'translate3d(0,0,0)'},
      {transform: `translate3d(${-distance}px,0,0)`}
    ], {duration, iterations: Infinity, easing: 'linear'});
    animation.currentTime = Math.max(0, progress % 1) * duration;
    updatePlayback();
  }

  viewport.addEventListener('pointerenter', event => {
    if (event.pointerType === 'mouse') { hovering = true; updatePlayback(); }
  });
  viewport.addEventListener('pointerleave', event => {
    if (event.pointerType === 'mouse') { hovering = false; updatePlayback(); }
  });
  viewport.addEventListener('pointerdown', event => {
    if (event.pointerType === 'touch') { touching = true; updatePlayback(); }
  });
  viewport.addEventListener('mousedown', event => {
    // The visible copies open the same inspection without stealing keyboard focus.
    if (event.target.closest('[data-featured-copy] [data-inspect-card]')) event.preventDefault();
  });
  window.addEventListener('pointerup', () => { touching = false; updatePlayback(); });
  window.addEventListener('pointercancel', () => { touching = false; updatePlayback(); });

  viewport.addEventListener('focusin', event => {
    if (motion.matches || manual || !original.contains(event.target) || !event.target.matches(':focus-visible')) return;
    // Keyboard navigation uses a normal scrollable list instead of chasing moving buttons.
    manual = true;
    rebuild();
    event.target.scrollIntoView({block: 'nearest', inline: 'nearest'});
  });

  function releaseManual() {
    if (!manual || viewport.contains(document.activeElement) || document.querySelector('.card-inspection[open]')) return;
    manual = false;
    rebuild();
  }
  viewport.addEventListener('focusout', () => requestAnimationFrame(releaseManual));

  document.addEventListener('click', event => {
    if (!event.target.closest('[data-inspect-card]') || !viewport.contains(event.target)) return;
    const dialog = document.querySelector('.card-inspection[open]');
    if (!dialog) return;
    inspecting = true;
    updatePlayback();
    dialog.addEventListener('close', () => { inspecting = false; releaseManual(); updatePlayback(); }, {once: true});
  });
  document.addEventListener('visibilitychange', updatePlayback);
  motion.addEventListener('change', rebuild);
  if ('ResizeObserver' in window) {
    new ResizeObserver(() => {
      if (viewport.clientWidth !== lastWidth || Math.abs(original.getBoundingClientRect().width - lastDistance) > .5) rebuild();
    }).observe(viewport);
  } else window.addEventListener('resize', rebuild);
  if ('IntersectionObserver' in window) {
    new IntersectionObserver(([entry]) => { onscreen = entry.isIntersecting; updatePlayback(); }).observe(viewport);
  }
  rebuild();
})();
