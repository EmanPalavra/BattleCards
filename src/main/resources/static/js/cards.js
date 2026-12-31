(() => {
  if (typeof HTMLDialogElement === 'undefined' || typeof HTMLDialogElement.prototype.showModal !== 'function') return;
  document.documentElement.classList.add('card-inspection-ready');
  document.querySelectorAll('[data-inspect-card]').forEach(button => { button.hidden = false; });

  let dialog;
  let inspectionRevision = 0;
  const previews = new Map();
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
        <div class="inspection-actions">
          <button type="button" class="button secondary inspection-toggle" aria-controls="card-inspection-effect" aria-expanded="false" hidden>Read effect</button>
          <form method="dialog"><button class="button secondary inspection-close" aria-label="Close card inspection" autofocus>×</button></form>
        </div>
      </header>
      <div class="inspection-card"></div>
      <section id="card-inspection-effect" class="inspection-effect" aria-labelledby="card-inspection-effect-title" hidden>
        <h3 id="card-inspection-effect-title">Effect rules</h3>
        <p class="inspection-effect-copy"></p>
      </section>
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
    inspection.querySelector('.inspection-toggle').addEventListener('click', () => {
      const expanded = !inspection.hasAttribute('data-effect-open');
      reset();
      setEffectOpen(inspection, expanded);
      if (expanded && !window.matchMedia('(min-width: 900px)').matches) {
        inspection.querySelector('.inspection-effect').scrollIntoView({ block: 'nearest' });
      }
    });
    inspection.addEventListener('close', () => {
      inspectionRevision++;
      reset();
      stage.replaceChildren();
      setEffectText(inspection, '');
    });
    document.body.append(inspection);
    return inspection;
  }

  function setEffectOpen(inspection, open) {
    const toggle = inspection.querySelector('.inspection-toggle');
    const expanded = open && !toggle.hidden;
    toggle.setAttribute('aria-expanded', String(expanded));
    toggle.textContent = (expanded ? 'Hide ' : 'Read ') + (toggle.dataset.label || 'effect');
    inspection.querySelector('.inspection-effect').hidden = !expanded;
    inspection.toggleAttribute('data-effect-open', expanded);
    if (!expanded) inspection.scrollTop = 0;
  }

  function setEffectText(inspection, text, isEffect = true) {
    const toggle = inspection.querySelector('.inspection-toggle');
    toggle.hidden = !text;
    toggle.dataset.label = isEffect ? 'effect' : 'description';
    inspection.querySelector('.inspection-effect h3').textContent = isEffect ? 'Effect rules' : 'Card description';
    inspection.querySelector('.inspection-effect-copy').textContent = text;
    setEffectOpen(inspection, false);
  }

  async function loadPreview(url) {
    if (previews.has(url)) return previews.get(url);
    const controller = new AbortController();
    const timeout = setTimeout(() => controller.abort(), 10000);
    try {
      const response = await fetch(url, { signal: controller.signal });
      if (!response.ok) throw new Error('Preview unavailable');
      const page = new DOMParser().parseFromString(await response.text(), 'text/html');
      const source = page.querySelector('.trading-card');
      if (!source) throw new Error('Preview unavailable');
      if (previews.size >= 16) previews.delete(previews.keys().next().value);
      previews.set(url, source);
      return source;
    } finally {
      clearTimeout(timeout);
    }
  }

  function displayCard(source) {
    const card = source.cloneNode(true);
    card.querySelectorAll('[data-inspect-card]').forEach(button => button.remove());
    card.dataset.variant = 'detail';
    dialog ??= createInspection();
    const name = card.querySelector('.card-name');
    dialog.querySelector('h2').textContent = name.textContent.trim();
    dialog.querySelector('.inspection-monster').textContent = [card.dataset.monsterClass, Number(card.dataset.level) > 0 ? 'Level ' + card.dataset.level : '', card.dataset.effectCategory, card.dataset.cardType === 'MONSTER' ? card.dataset.combatRole : ''].filter(Boolean).join(' · ');
    dialog.toggleAttribute('data-show-name', name.classList.contains('card-name-long'));
    const description = card.querySelector('.card-description');
    const isEffect = description?.classList.contains('card-effect');
    const fullText = (isEffect ? card.dataset.fullEffect : '') || description?.textContent.trim() || '';
    setEffectText(dialog, fullText, isEffect);
    dialog.querySelector('.inspection-card').replaceChildren(card);
    if (!dialog.open) dialog.showModal();
    fitCardTitle(card);
    fitCardCopy(card);
    queueFit(card);
  }

  document.addEventListener('click', async event => {
    const trigger = event.target.closest('[data-inspect-card]');
    if (!trigger) return;
    const templateId = trigger.dataset.inspectCard;
    const source = templateId
      ? document.getElementById(templateId)?.content.firstElementChild
      : trigger.closest('.trading-card');
    if (source) {
      displayCard(source);
      return;
    }
    const url = trigger.dataset.inspectUrl;
    if (!url) return;
    dialog ??= createInspection();
    const ticket = ++inspectionRevision;
    dialog.setAttribute('data-show-name', '');
    dialog.querySelector('h2').textContent = trigger.textContent.trim();
    dialog.querySelector('.inspection-monster').textContent = '';
    setEffectText(dialog, '');
    dialog.querySelector('.inspection-card').textContent = 'Loading card…';
    if (!dialog.open) dialog.showModal();
    try {
      const preview = await loadPreview(url);
      if (dialog.open && ticket === inspectionRevision) displayCard(preview);
    } catch {
      if (dialog.open && ticket === inspectionRevision) {
        dialog.querySelector('.inspection-card').textContent = 'Card preview unavailable. Close and try again.';
      }
    }
  });
})();
