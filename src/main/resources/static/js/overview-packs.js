(() => {
  const grid = document.querySelector('[data-pack-showcase]');
  if (!grid) return;
  const reduced = matchMedia('(prefers-reduced-motion: reduce)');
  let visible = true;
  function updateMotion() {
    grid.dataset.visible = String(visible && !document.hidden && !reduced.matches);
  }
  if ('IntersectionObserver' in window) {
    new IntersectionObserver(([entry]) => { visible = entry.isIntersecting; updateMotion(); }).observe(grid);
  }
  document.addEventListener('visibilitychange', updateMotion);
  reduced.addEventListener('change', updateMotion);
  updateMotion();

  // Track only the active pack and batch pointer updates into one animation frame.
  grid.querySelectorAll('.overview-pack').forEach(pack => {
    const stage = pack.querySelector('.overview-pack-art');
    let frame = 0;
    let bounds;
    const reset = () => {
      cancelAnimationFrame(frame);
      frame = 0;
      bounds = undefined;
      ['--stage-x','--stage-y','--stage-tilt-x','--stage-tilt-y'].forEach(property => pack.style.removeProperty(property));
    };
    stage.addEventListener('pointerenter', () => { bounds = stage.getBoundingClientRect(); });
    stage.addEventListener('pointermove', event => {
      if (reduced.matches || event.pointerType === 'touch') return;
      bounds ??= stage.getBoundingClientRect();
      const x = Math.max(0, Math.min(1, (event.clientX - bounds.left) / bounds.width));
      const y = Math.max(0, Math.min(1, (event.clientY - bounds.top) / bounds.height));
      cancelAnimationFrame(frame);
      frame = requestAnimationFrame(() => {
        pack.style.setProperty('--stage-x', `${(x * 100).toFixed(1)}%`);
        pack.style.setProperty('--stage-y', `${(y * 100).toFixed(1)}%`);
        pack.style.setProperty('--stage-tilt-x', `${(5 + (.5 - y) * 19).toFixed(2)}deg`);
        pack.style.setProperty('--stage-tilt-y', `${(-5 + (x - .5) * 44).toFixed(2)}deg`);
      });
    });
    stage.addEventListener('pointerleave', reset);
    stage.addEventListener('pointercancel', reset);
    reduced.addEventListener('change', reset);
  });
})();
