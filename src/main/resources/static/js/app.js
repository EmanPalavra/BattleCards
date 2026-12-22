const passwordToggle = document.querySelector('[data-password-toggle]');
if (passwordToggle) {
  const password = document.getElementById(passwordToggle.getAttribute('aria-controls'));
  passwordToggle.addEventListener('click', () => {
    const show = password.type === 'password';
    password.type = show ? 'text' : 'password';
    passwordToggle.textContent = show ? 'Hide' : 'Show';
  });
  passwordToggle.hidden = false;
}

document.querySelectorAll('form[data-confirm]').forEach(form => {
  form.addEventListener('submit', event => {
    if (!window.confirm(form.dataset.confirm)) {
      event.preventDefault();
    }
  });
});

document.querySelectorAll('[data-pack-purchase]').forEach(form => {
  form.addEventListener('submit', event => {
    if (event.defaultPrevented) return;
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

const foilTarget = '.pack-tile, .trading-card:is(.super-rare,.ultra-rare,.secret-rare,.ultimate-rare,.astral-rare)';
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
