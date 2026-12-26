const favoriteSlots = Array.from(document.querySelectorAll('[data-favorites-form] select'));
function syncFavoriteOptions() {
  const selected = new Set(favoriteSlots.map(slot => slot.value).filter(Boolean));
  favoriteSlots.forEach(slot => {
    Array.from(slot.options).forEach(option => {
      option.disabled = option.value !== slot.value && selected.has(option.value);
    });
  });
}

favoriteSlots.forEach(slot => slot.addEventListener('change', syncFavoriteOptions));
syncFavoriteOptions();

const favoriteNotice = document.querySelector('[data-favorites-saved="true"]');
if (favoriteNotice) window.setTimeout(() => favoriteNotice.remove(), 5000);

const cardPicker = document.getElementById('favorite-picker');
if (typeof cardPicker?.showPopover === 'function') {
  cardPicker.hidden = false;
  const search = cardPicker.querySelector('input');
  const title = cardPicker.querySelector('h3');
  const options = cardPicker.querySelector('.favorite-options');
  const noResults = cardPicker.querySelector('.favorite-no-results');
  let activeTrigger;

  function showCard(thumb, option) {
    thumb.className = option.value ? 'favorite-thumb artwork art-' + option.dataset.art : 'favorite-thumb';
    thumb.textContent = option.value ? '' : '+';
  }

  favoriteSlots.forEach(select => {
    const slot = select.closest('.favorite-slot');
    const trigger = slot.querySelector('.favorite-trigger');
    const label = slot.querySelector('label');
    const caption = trigger.querySelector('strong');
    const rarity = trigger.querySelector('small');
    const update = () => {
      const selected = select.selectedOptions[0];
      showCard(trigger.querySelector('.favorite-thumb'), selected);
      caption.textContent = selected.value ? selected.textContent : 'Choose a card';
      rarity.textContent = selected.dataset.rarity || 'Empty slot';
      trigger.setAttribute('aria-label', label.textContent + ': ' + caption.textContent);
    };
    trigger.addEventListener('click', () => {
      if (cardPicker.matches(':popover-open')) cardPicker.hidePopover();
      activeTrigger?.setAttribute('aria-expanded', 'false');
      activeTrigger = trigger;
      title.textContent = 'Choose a card · ' + label.textContent;
      search.value = '';
      options.replaceChildren();
      for (const option of select.options) {
        if (option.disabled) continue;
        const item = document.createElement('button');
        const thumb = document.createElement('span');
        const copy = document.createElement('span');
        const name = document.createElement('strong');
        const detail = document.createElement('small');
        item.type = 'button';
        item.className = 'favorite-option';
        item.setAttribute('aria-pressed', String(option.selected));
        if (!option.value) item.dataset.clearSlot = '';
        thumb.setAttribute('aria-hidden', 'true');
        showCard(thumb, option);
        name.textContent = option.value ? option.textContent : 'Leave slot empty';
        detail.textContent = option.dataset.rarity || '';
        copy.append(name, detail);
        item.append(thumb, copy);
        item.addEventListener('click', () => {
          select.value = option.value;
          select.dispatchEvent(new Event('change'));
          cardPicker.hidePopover();
          trigger.focus();
        });
        options.append(item);
      }
      search.dispatchEvent(new Event('input'));
      const bounds = trigger.getBoundingClientRect();
      cardPicker.style.setProperty('--picker-x', Math.max(12, Math.min(bounds.left, document.documentElement.clientWidth - 344)) + 'px');
      cardPicker.style.setProperty('--picker-y', Math.max(12, Math.min(bounds.bottom + 8, window.innerHeight - 434)) + 'px');
      trigger.setAttribute('aria-expanded', 'true');
      cardPicker.showPopover({ source: trigger });
      options.scrollTop = 0;
      search.focus();
    });
    select.addEventListener('change', update);
    select.hidden = true;
    trigger.hidden = false;
    update();
  });

  search.addEventListener('input', () => {
    const query = search.value.trim().toLowerCase();
    let matches = 0;
    for (const item of options.children) {
      item.hidden = !item.textContent.toLowerCase().includes(query) || Boolean(query && item.hasAttribute('data-clear-slot'));
      if (!item.hidden) matches++;
    }
    noResults.hidden = matches > 0;
  });
  cardPicker.addEventListener('toggle', event => {
    if (event.newState === 'closed') activeTrigger?.setAttribute('aria-expanded', 'false');
  });
}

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
    submit.disabled = !file;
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
