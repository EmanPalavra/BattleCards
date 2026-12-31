(() => {
  const shop = document.querySelector('.shop-content');
  if (!shop) return;
  const tiles = [...shop.querySelectorAll('.shop-tile')];
  const reduced = () => document.documentElement.hasAttribute('data-reduced-pack-effects');
  const opening = () => document.documentElement.hasAttribute('data-pack-opening-active');
  const inView = new Set();
  const resets = [];

  function updateMotion() {
    for (const tile of tiles) {
      tile.dataset.stageVisible = String(inView.has(tile) && !document.hidden && !reduced() && !opening());
    }
    if (document.hidden || reduced() || opening()) resets.forEach(reset => reset());
  }

  if ('IntersectionObserver' in window) {
    const observer = new IntersectionObserver(entries => {
      entries.forEach(entry => {
        if (entry.isIntersecting) inView.add(entry.target);
        else inView.delete(entry.target);
      });
      updateMotion();
    }, { threshold: .08 });
    tiles.forEach(tile => observer.observe(tile));
  } else {
    tiles.forEach(tile => inView.add(tile));
  }
  document.addEventListener('visibilitychange', updateMotion);
  document.addEventListener('packmotionchange', updateMotion);
  document.addEventListener('packopeningchange', updateMotion);
  updateMotion();

  // Only the pointer's active pack needs transform updates.
  tiles.forEach((tile, index) => {
    tile.style.setProperty('--shop-delay', -(index * 1.16 % 5.7) + 's');
    const stage = tile.querySelector('.shop-stage');
    let frame = 0;
    let pointer;
    const reset = () => {
      cancelAnimationFrame(frame);
      frame = 0;
      pointer = undefined;
      ['--glint-x', '--glint-y', '--tilt-x', '--tilt-y'].forEach(key => tile.style.removeProperty(key));
    };
    resets.push(reset);
    stage.addEventListener('pointermove', event => {
      if (reduced() || opening() || event.pointerType === 'touch') return;
      pointer = { x: event.clientX, y: event.clientY };
      if (frame) return;
      frame = requestAnimationFrame(() => {
        frame = 0;
        const bounds = stage.getBoundingClientRect();
        if (!pointer || !bounds.width || !bounds.height) return;
        const x = Math.max(0, Math.min(1, (pointer.x - bounds.left) / bounds.width));
        const y = Math.max(0, Math.min(1, (pointer.y - bounds.top) / bounds.height));
        tile.style.setProperty('--glint-x', (x * 100).toFixed(1) + '%');
        tile.style.setProperty('--glint-y', (y * 100).toFixed(1) + '%');
        tile.style.setProperty('--tilt-x', (5 + (.5 - y) * 19).toFixed(1) + 'deg');
        tile.style.setProperty('--tilt-y', (-5 + (x - .5) * 44).toFixed(1) + 'deg');
      });
    });
    stage.addEventListener('pointerleave', reset);
    stage.addEventListener('pointercancel', reset);
  });

  if (typeof HTMLDialogElement === 'undefined' || !HTMLDialogElement.prototype.showModal) return;

  // Reuse server-rendered details, so odds and eligible cards never drift from the purchase rules.
  const dialog = document.createElement('dialog');
  dialog.className = 'shop-detail-dialog';
  dialog.setAttribute('aria-labelledby', 'shop-dialog-title');
  dialog.innerHTML = '<header class="shop-dialog-header"><h2 id="shop-dialog-title"></h2>'
    + '<button type="button" class="shop-dialog-close" aria-label="Close pack details">×</button></header>'
    + '<div class="shop-dialog-body"></div>';
  document.body.append(dialog);
  const title = dialog.querySelector('h2');
  const body = dialog.querySelector('.shop-dialog-body');
  const close = dialog.querySelector('.shop-dialog-close');
  let active;
  close.addEventListener('click', () => dialog.close());
  dialog.addEventListener('click', event => {
    if (event.target !== dialog) return;
    const { left, right, top, bottom } = dialog.getBoundingClientRect();
    if (event.clientX < left || event.clientX > right || event.clientY < top || event.clientY > bottom) dialog.close();
  });
  dialog.addEventListener('close', () => {
    if (!active) return;
    active.disclosure.append(active.panel);
    active.summary.focus({ preventScroll: true });
    active = undefined;
  });

  tiles.forEach(tile => {
    const disclosure = tile.querySelector('[data-pack-detail]');
    const summary = disclosure.querySelector('summary');
    const panel = disclosure.querySelector('.shop-pool-content');
    const list = panel.querySelector('.shop-eligible');
    const input = panel.querySelector('[data-pool-search]');
    const count = panel.querySelector('[data-eligible-count]');
    const empty = panel.querySelector('[data-pool-empty]');
    const entries = [...list.querySelectorAll('li')];
    list.prepend(...entries.filter(entry => entry.dataset.featured === 'true'));
    input.closest('label').hidden = false;
    function filter() {
      const query = input.value.trim().toLowerCase();
      let matches = 0;
      entries.forEach(entry => {
        const matched = entry.textContent.toLowerCase().includes(query);
        entry.hidden = !matched;
        if (matched) matches++;
      });
      count.textContent = matches + ' / ' + entries.length;
      empty.hidden = matches !== 0;
    }
    input.addEventListener('input', filter);
    summary.setAttribute('aria-haspopup', 'dialog');
    summary.addEventListener('click', event => {
      event.preventDefault();
      if (dialog.open || active) return;
      disclosure.open = false;
      title.textContent = tile.querySelector('h3').textContent;
      dialog.dataset.cover = tile.dataset.cover;
      input.value = '';
      filter();
      list.scrollTop = 0;
      active = { disclosure, summary, panel };
      body.append(panel);
      dialog.showModal();
      dialog.scrollTop = 0;
      close.focus({ preventScroll: true });
    });
  });
})();
