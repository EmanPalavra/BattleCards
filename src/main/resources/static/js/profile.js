(() => {
  const form = document.querySelector('[data-avatar-form]');
  if (!form) return;

  const picker = form.querySelector('input[type="file"]');
  const submit = form.querySelector('button');
  const preview = document.querySelector('[data-avatar-preview]');
  const savedPicture = preview.querySelector('.avatar');
  const newPicture = preview.querySelector('.pending-avatar');
  const error = document.querySelector('[data-avatar-error]');
  let previewUrl;

  picker.addEventListener('change', () => {
    if (previewUrl) URL.revokeObjectURL(previewUrl);
    const file = picker.files[0];
    previewUrl = file ? URL.createObjectURL(file) : undefined;
    newPicture.hidden = !previewUrl;
    savedPicture.hidden = Boolean(previewUrl);
    if (previewUrl) newPicture.src = previewUrl;
    else newPicture.removeAttribute('src');
    error.textContent = '';
  });

  form.addEventListener('submit', async event => {
    event.preventDefault();
    const file = picker.files[0];
    if (!file || submit.disabled) return;
    if (file.size > 5 * 1024 * 1024) {
      error.textContent = 'Choose an image of 5 MB or less.';
      return;
    }

    submit.disabled = true;
    picker.disabled = true;
    error.textContent = '';
    try {
      const response = await fetch(form.action, {
        method: 'POST',
        headers: { [form.dataset.csrfHeader]: form.dataset.csrfToken },
        body: file
      });
      if (response.status === 204) {
        window.location.assign(form.dataset.successUrl);
        return;
      }
      if (response.redirected) {
        window.location.assign(response.url);
        return;
      }
      if ([400, 413].includes(response.status)) {
        error.textContent = await response.text();
      } else if (response.status === 415) {
        error.textContent = 'Choose a JPG or PNG image.';
      } else {
        error.textContent = 'Couldn’t save your picture. Reload your profile and try again.';
      }
    } catch {
      error.textContent = 'Couldn’t save your picture. Check your connection and try again.';
    } finally {
      submit.disabled = false;
      picker.disabled = false;
    }
  });

  form.hidden = false;
})();
