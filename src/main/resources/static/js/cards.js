(() => {
  if (typeof HTMLDialogElement === 'undefined' || typeof HTMLDialogElement.prototype.showModal !== 'function') return;
  document.documentElement.classList.add('card-inspection-ready');
  document.querySelectorAll('[data-inspect-card]').forEach(button => { button.hidden = false; });

  let dialog;
  const motion = window.matchMedia('(prefers-reduced-motion: reduce)');
  const reflectionProperties = ['--light-x', '--light-y', '--card-tilt-x', '--card-tilt-y'];

  // Fit title and rules text to their respective print areas, never the other way around.
  // Recalculate for card widths, including cards dynamically inserted into the arena.
  const pendingCards = new Set();
  let fitFrame;
  function fitSingleLine(panel, property, maximum, minimum = 1.5) {
    const label = panel?.querySelector('span');
    if (!label?.clientWidth || !maximum) return;
    let high = maximum;
    const size = value => panel.style.setProperty(property, value.toFixed(2) + 'px');
    const fits = () => label.scrollWidth <= label.clientWidth;
    size(high);
    if (fits()) return;
    let low = Math.min(minimum, high);
    for (let i = 0; i < 10; i++) {
      const mid = (low + high) / 2;
      size(mid);
      if (fits()) low = mid;
      else high = mid;
    }
    size(low);
  }

  function fitCardTitle(card) {
    fitSingleLine(card.querySelector('.card-name'), '--card-title-size', card.clientWidth * .0735);
    // The caption occupies the top arc of a round element badge, above the glyph.
    const badge = card.querySelector('.card-element');
    fitSingleLine(badge, '--card-element-size', Math.min(card.clientWidth * .0235, (badge?.clientWidth || 0) * .195), .4);
  }

  function fitCardCopy(card) {
    const description = card.querySelector('.card-description');
    if (!description?.clientWidth || !description.clientHeight) return;
    let high = card.clientWidth * .050;
    let low = Math.min(1, high);
    const size = value => description.style.setProperty('--card-copy-size', (Math.floor(value * 100) / 100) + 'px');
    const fits = () => description.scrollHeight <= description.clientHeight && description.scrollWidth <= description.clientWidth;
    size(high);
    if (!fits()) {
      size(low);
      if (fits()) {
        for (let i = 0; i < 11; i++) {
          const mid = (low + high) / 2;
          size(mid);
          if (fits()) low = mid;
          else high = mid;
        }
        size(low);
      }
    }
    // Preserve access to the entire rule even if a browser enforces a larger minimum font size.
    if (!fits()) description.tabIndex = 0;
    else description.removeAttribute('tabindex');
  }

  function queueFit(card) {
    pendingCards.add(card);
    if (fitFrame !== undefined) return;
    fitFrame = requestAnimationFrame(() => {
      fitFrame = undefined;
      pendingCards.forEach(card => {
        if (!card.isConnected) return;
        fitCardTitle(card);
        if (card.dataset.variant !== 'mini') fitCardCopy(card);
      });
      pendingCards.clear();
    });
  }

  const resizeCards = new ResizeObserver(entries => entries.forEach(entry => queueFit(entry.target)));
  function visitCards(node, callback) {
    if (!(node instanceof Element)) return;
    const selector = '.trading-card';
    if (node.matches(selector)) callback(node);
    node.querySelectorAll(selector).forEach(callback);
  }
  const observeCard = card => {
    card.querySelectorAll('[data-inspect-card]').forEach(button => { button.hidden = false; });
    resizeCards.observe(card);
    queueFit(card);
  };
  visitCards(document.body, observeCard);
  new MutationObserver(records => records.forEach(record => {
    record.removedNodes.forEach(node => visitCards(node, card => resizeCards.unobserve(card)));
    record.addedNodes.forEach(node => visitCards(node, observeCard));
  })).observe(document.body, { childList: true, subtree: true });
  document.fonts?.ready.then(() => visitCards(document.body, queueFit));

  function createInspection() {
    const inspection = document.createElement('dialog');
    inspection.className = 'card-inspection';
    inspection.setAttribute('aria-labelledby', 'card-inspection-title');
    inspection.innerHTML = `
      <header class="inspection-heading">
        <div><h2 id="card-inspection-title"></h2><p class="inspection-monster"></p></div>
        <form method="dialog"><button class="button secondary inspection-close" aria-label="Close card inspection" autofocus>×</button></form>
      </header>
      <div class="inspection-card"></div>
      <p class="inspection-effect" hidden></p>
    `;
    const stage = inspection.querySelector('.inspection-card');
    let bounds;
    const reset = () => {
      bounds = undefined;
      const card = stage.firstElementChild;
      if (!card) return;
      card.removeAttribute('data-reflecting');
      reflectionProperties.forEach(property => card.style.removeProperty(property));
    };
    stage.addEventListener('pointerenter', () => { bounds = stage.getBoundingClientRect(); });
    stage.addEventListener('pointermove', event => {
      if (motion.matches || event.pointerType === 'touch') return;
      const card = stage.firstElementChild;
      if (!card) return;
      bounds ??= stage.getBoundingClientRect();
      const x = Math.max(0, Math.min(1, (event.clientX - bounds.left) / bounds.width));
      const y = Math.max(0, Math.min(1, (event.clientY - bounds.top) / bounds.height));
      card.setAttribute('data-reflecting', '');
      card.style.setProperty('--light-x', (x * 100).toFixed(1) + '%');
      card.style.setProperty('--light-y', (y * 100).toFixed(1) + '%');
      card.style.setProperty('--card-tilt-x', ((.5 - y) * 11).toFixed(1) + 'deg');
      card.style.setProperty('--card-tilt-y', ((x - .5) * 13).toFixed(1) + 'deg');
    });
    stage.addEventListener('pointerleave', reset);
    stage.addEventListener('pointercancel', reset);
    inspection.addEventListener('scroll', reset, { passive: true });
    inspection.addEventListener('close', () => {
      reset();
      stage.replaceChildren();
      inspection.querySelector('.inspection-effect').hidden = true;
    });
    document.body.append(inspection);
    return inspection;
  }

  document.addEventListener('click', event => {
    const trigger = event.target.closest('[data-inspect-card]');
    if (!trigger) return;
    const templateId = trigger.dataset.inspectCard;
    const source = templateId
      ? document.getElementById(templateId)?.content.firstElementChild
      : trigger.closest('.trading-card');
    if (!source) return;
    const card = source.cloneNode(true);
    card.querySelectorAll('[data-inspect-card]').forEach(button => button.remove());
    card.dataset.variant = 'detail';
    dialog ??= createInspection();
    const name = card.querySelector('.card-name');
    dialog.querySelector('h2').textContent = name.textContent.trim();
    dialog.querySelector('.inspection-monster').textContent = [card.dataset.monsterClass, Number(card.dataset.level) > 0 ? 'Level ' + card.dataset.level : '', card.dataset.effectCategory, card.dataset.cardType === 'MONSTER' ? card.dataset.combatRole : ''].filter(Boolean).join(' · ');
    dialog.toggleAttribute('data-show-name', name.classList.contains('card-name-long'));
    dialog.querySelector('.inspection-card').replaceChildren(card);
    dialog.showModal();
    fitCardTitle(card);
    const description = card.querySelector('.card-description');
    fitCardCopy(card);
    const overflows = description.scrollHeight > description.clientHeight;
    if (overflows) description.tabIndex = 0;
    const fullEffect = dialog.querySelector('.inspection-effect');
    if (card.dataset.fullEffect || overflows) {
      fullEffect.textContent = card.dataset.fullEffect || description.textContent.trim();
      fullEffect.hidden = false;
    }
    queueFit(card);
  });
})();
