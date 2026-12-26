(() => {
  document.addEventListener('submit', (event) => {
    const form = event.target;
    if (!form.matches('[data-salvage-form]')) return;
    if (form.dataset.submitting === 'true') {
      event.preventDefault();
      return;
    }
    form.dataset.submitting = 'true';
    const btn = form.querySelector('button[type="submit"]');
    if (btn) {
      btn.disabled = true;
      btn.textContent = 'Salvaging…';
    }
  });
})();
