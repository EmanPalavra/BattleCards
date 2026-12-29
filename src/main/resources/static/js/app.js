document.querySelectorAll('[data-password-toggle]').forEach(passwordToggle => {
  const password = document.getElementById(passwordToggle.getAttribute('aria-controls'));
  passwordToggle.addEventListener('click', () => {
    const show = password.type === 'password';
    password.type = show ? 'text' : 'password';
    passwordToggle.textContent = show ? 'Hide' : 'Show';
    passwordToggle.setAttribute('aria-pressed', String(show));
  });
  passwordToggle.hidden = false;
});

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
