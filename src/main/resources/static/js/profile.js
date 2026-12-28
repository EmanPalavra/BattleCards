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

const passwordForm = document.querySelector('[data-profile-password-form]');
if (passwordForm) {
  const password = passwordForm.querySelector('[name="newPassword"]');
  const confirmation = passwordForm.querySelector('[name="confirmPassword"]');
  const feedback = passwordForm.querySelector('[data-password-feedback]');
  function checkPassword() {
    const tooLong = new TextEncoder().encode(password.value).length > 72;
    password.setCustomValidity(tooLong ? 'Use no more than 72 UTF-8 bytes.' : '');
    const mismatch = confirmation.value && password.value !== confirmation.value;
    confirmation.setCustomValidity(mismatch ? 'Passwords do not match.' : '');
    if (!password.value || !confirmation.value) {
      feedback.textContent = '';
    } else {
      const valid = !tooLong && !mismatch && password.value.length >= 8;
      feedback.dataset.valid = String(valid);
      feedback.textContent = valid ? 'Passwords match.' : tooLong ? 'Password is too long.' : mismatch ? 'Passwords do not match.' : 'Use at least 8 characters.';
    }
  }
  password.addEventListener('input', checkPassword);
  confirmation.addEventListener('input', checkPassword);
  passwordForm.addEventListener('submit', event => {
    checkPassword();
    if (!passwordForm.reportValidity()) event.preventDefault();
  });
}