(() => {
  if (typeof HTMLDialogElement === 'undefined' || typeof HTMLDialogElement.prototype.showModal !== 'function') return;
  document.documentElement.classList.add('card-inspection-ready');
  document.querySelectorAll('[data-inspect-card]').forEach(button => { button.hidden = false; });

  let dialog;
  const motion = window.matchMedia('(prefers-reduced-motion: reduce)');
  const reflectionProperties = ['--light-x', '--light-y', '--card-tilt-x', '--card-tilt-y'];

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
    dialog.querySelector('.inspection-monster').textContent = card.dataset.monsterClass + ' · ' + card.dataset.combatRole;
    dialog.toggleAttribute('data-show-name', name.classList.contains('card-name-long'));
    dialog.querySelector('.inspection-card').replaceChildren(card);
    dialog.showModal();
    const description = card.querySelector('.card-description');
    const overflows = description.scrollHeight > description.clientHeight;
    if (overflows) description.tabIndex = 0;
    const fullEffect = dialog.querySelector('.inspection-effect');
    if (card.hasAttribute('data-ember-rules') && (overflows || trigger.matches('.card-read-more'))) {
      fullEffect.textContent = (description.querySelector('span') ?? description).textContent.trim();
      fullEffect.hidden = false;
      if (trigger.matches('.card-read-more')) fullEffect.scrollIntoView({ block: 'nearest' });
    }
  });
})();
