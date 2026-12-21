document.querySelectorAll('form[data-confirm]').forEach(form => {
  form.addEventListener('submit', event => {
    if (!window.confirm(form.dataset.confirm)) {
      event.preventDefault();
    }
  });
});

document.querySelectorAll('[data-pack-purchase]').forEach(form => {
  form.addEventListener('submit', () => {
    form.dataset.submitted = '';
    form.querySelector('button').disabled = true;
  });
});

window.addEventListener('pageshow', event => {
  if (!event.persisted) return;
  document.querySelectorAll('[data-pack-purchase][data-submitted]').forEach(form => {
    form.querySelector('button').disabled = false;
    delete form.dataset.submitted;
  });
});

const artSelect = document.querySelector('[data-art-select]');
if (artSelect) {
  const preview = document.querySelector('[data-art-preview]');
  artSelect.addEventListener('change', () => {
    preview.className = 'artwork editor-art art-' + artSelect.value;
  });
}

const opening = document.querySelector('#pack-opening');
if (opening) {
  setUpOpening(opening);
}

const foilTarget = '.pack-tile, .trading-card.epic, .trading-card.legendary';
document.addEventListener('pointermove', event => {
  if (event.pointerType === 'touch' || window.matchMedia('(prefers-reduced-motion: reduce)').matches) return;
  const item = event.target.closest(foilTarget);
  if (!item) return;
  const surface = item.querySelector('.pack-visual') || item;
  const bounds = surface.getBoundingClientRect();
  const x = Math.max(0, Math.min(1, (event.clientX - bounds.left) / bounds.width));
  const y = Math.max(0, Math.min(1, (event.clientY - bounds.top) / bounds.height));
  item.style.setProperty('--glint-x', (x * 100).toFixed(1) + '%');
  item.style.setProperty('--glint-y', (y * 100).toFixed(1) + '%');
  item.style.setProperty('--tilt-x', ((.5 - y) * 12).toFixed(1) + 'deg');
  item.style.setProperty('--tilt-y', ((x - .5) * 21).toFixed(1) + 'deg');
});

document.addEventListener('pointerout', event => {
  const item = event.target.closest(foilTarget);
  if (!item || (event.relatedTarget instanceof Node && item.contains(event.relatedTarget))) return;
  ['--glint-x', '--glint-y', '--tilt-x', '--tilt-y'].forEach(property => item.style.removeProperty(property));
});

function setUpOpening(panel) {
  const pulls = Array.from(panel.querySelectorAll('template[data-pull]'));
  const stage = panel.querySelector('[data-stage]');
  const wrapper = panel.querySelector('[data-wrapper]');
  const booster = wrapper.querySelector('.booster');
  const seal = booster.querySelector('.booster-seal');
  const deck = panel.querySelector('[data-deck]');
  const flipper = panel.querySelector('[data-flipper]');
  const face = panel.querySelector('[data-face]');
  const controls = panel.querySelector('[data-controls]');
  const button = panel.querySelector('[data-progress]');
  const status = panel.querySelector('#opening-status');
  const recap = panel.querySelector('[data-recap]');
  const reducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)');
  let index = 0;
  let phase = 'sealed';

  function finishMotion(...elements) {
    if (reducedMotion.matches) return Promise.resolve();
    const animations = elements.flatMap(element => element.getAnimations());
    return Promise.allSettled(animations.map(animation => animation.finished));
  }

  function showBack() {
    phase = 'face-down';
    delete stage.dataset.tier;
    deck.dataset.remaining = pulls.length - index;
    flipper.classList.add('reset-side');
    flipper.classList.remove('show-front');
    face.replaceChildren();
    face.setAttribute('aria-hidden', 'true');
    status.textContent = 'Card ' + (index + 1) + ' of ' + pulls.length;
    button.textContent = 'Flip card';
  }

  async function openWrapper() {
    panel.dataset.phase = 'turn';
    status.textContent = 'Turning the pack over…';
    await finishMotion(booster);
    panel.dataset.phase = 'tear';
    status.textContent = 'Opening the back seal…';
    await finishMotion(seal);
    wrapper.hidden = true;
    deck.hidden = false;
    panel.dataset.phase = 'stack';
    showBack();
    await finishMotion(deck);
  }

  async function flipCard() {
    const pull = pulls[index];
    face.replaceChildren(pull.content.cloneNode(true));
    flipper.classList.remove('reset-side');
    // Commit the face-down transform before starting the flip.
    flipper.getBoundingClientRect();
    flipper.classList.add('show-front');
    await finishMotion(flipper);
    stage.dataset.tier = pull.dataset.tier;
    face.removeAttribute('aria-hidden');
    phase = 'face-up';
    status.textContent = pull.dataset.name + ' · ' + pull.dataset.rarity
      + ' · Card ' + (index + 1) + ' of ' + pulls.length;
    button.textContent = index + 1 === pulls.length ? 'View pack results' : 'Next card';
  }

  async function nextCard() {
    panel.dataset.phase = 'advance';
    await finishMotion(deck);
    showBack();
    panel.dataset.phase = 'draw';
    await finishMotion(deck);
  }

  function showResults() {
    stage.hidden = true;
    controls.hidden = true;
    pulls.forEach(pull => recap.append(pull.content.cloneNode(true)));
    recap.hidden = false;
    status.textContent = 'All ' + pulls.length + ' cards were added to your collection.';
    status.tabIndex = -1;
    status.focus({preventScroll: true});
  }

  if (!pulls.length) return;
  stage.hidden = false;
  controls.hidden = false;
  button.focus({preventScroll: true});
  panel.scrollIntoView({block: 'start', behavior: 'instant'});
  button.addEventListener('click', async () => {
    button.setAttribute('aria-disabled', 'true');
    button.disabled = true;
    try {
      if (phase === 'sealed') {
        await openWrapper();
      } else if (phase === 'face-down') {
        await flipCard();
      } else if (++index === pulls.length) {
        showResults();
      } else {
        await nextCard();
      }
    } finally {
      button.removeAttribute('aria-disabled');
      button.disabled = false;
      if (!controls.hidden && document.activeElement === document.body) {
        button.focus({preventScroll: true});
      }
    }
  });
}
