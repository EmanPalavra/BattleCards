(() => {
  document.querySelectorAll('[data-delete-deck]').forEach(form => form.addEventListener('submit', event => {
    if (!window.confirm('Delete this deck? Your collection will not be affected.')) event.preventDefault();
  }));
  document.querySelectorAll('[data-concede]').forEach(button => button.addEventListener('click', event => {
    if (!window.confirm('Concede this duel?')) event.preventDefault();
  }));
  const deployLane = document.getElementById('deploy-lane');
  const laneButtons = [...document.querySelectorAll('[data-pick-lane]')];
  if (deployLane) {
    const highlight = () => laneButtons.forEach(button => button.toggleAttribute('data-selected', button.dataset.pickLane === deployLane.value));
    deployLane.addEventListener('change', highlight);
    laneButtons.forEach(button => button.addEventListener('click', () => {
      deployLane.value = button.dataset.pickLane;
      highlight();
      document.querySelector('.duel-hand')?.scrollIntoView({block: 'nearest', behavior: 'smooth'});
      document.querySelector('[name="handIndex"]:not(:disabled)')?.focus({preventScroll: true});
    }));
  }
  const editor = document.querySelector('[data-deck-editor]');
  if (!editor) return;
  const cards = [...editor.querySelectorAll('.deck-card-option')];
  const max = Number(editor.dataset.max);
  const min = Number(editor.dataset.min);
  const output = editor.querySelector('[data-deck-total]');
  const status = editor.querySelector('[data-deck-status]');
  const meter = editor.querySelector('[data-deck-progress]');
  const selection = editor.querySelector('[data-deck-selection]');
  const save = editor.querySelector('[data-save-deck]');
  const number = card => Number(card.querySelector('[data-quantity]').value) || 0;
  const total = () => cards.reduce((sum, card) => sum + number(card), 0);
  function render() {
    const count = total();
    let weighted = 0, invalid = count > max;
    selection.replaceChildren();
    cards.forEach(card => {
      const input = card.querySelector('[data-quantity]');
      const copies = number(card);
      invalid ||= !Number.isInteger(copies) || copies < 0 || copies > Number(input.max);
      card.classList.toggle('selected', copies > 0);
      card.querySelector('[data-step="-1"]').disabled = copies <= 0;
      card.querySelector('[data-step="1"]').disabled = copies >= Number(input.max) || count >= max;
      if (copies > 0) {
        weighted += copies * Number(card.dataset.rank);
        const item = document.createElement('li');
        const name = document.createElement('span');
        const qty = document.createElement('b');
        name.textContent = card.dataset.name;
        qty.textContent = '×' + copies;
        item.append(name, qty);
        selection.append(item);
      }
    });
    if (!selection.children.length) {
      const item = document.createElement('li'); item.textContent = 'Choose cards to fill your deck.'; selection.append(item);
    }
    output.textContent = count;
    meter.setAttribute('aria-valuenow', count);
    meter.querySelector('i').style.width = Math.max(0, Math.min(100, count / max * 100)) + '%';
    editor.querySelector('[data-deck-level]').textContent = count > 0 ? (weighted / count).toFixed(1) : '0';
    status.textContent = invalid ? 'Check card quantities or deck capacity.' : count < min ? 'Draft · ' + (min - count) + ' more cards needed' : 'Battle ready';
    status.classList.toggle('invalid', invalid);
    status.classList.toggle('ready', !invalid && count >= min);
    save.disabled = invalid;
  }
  cards.forEach(card => {
    const input = card.querySelector('[data-quantity]');
    input.addEventListener('input', render);
    card.querySelectorAll('[data-step]').forEach(button => button.addEventListener('click', () => {
      const next = number(card) + Number(button.dataset.step);
      if (next >= 0 && next <= Number(input.max) && (next <= number(card) || total() < max)) input.value = next;
      if (Number(button.dataset.step) < 0 && number(card) > Number(input.max)) input.value = Math.max(0, next);
      render();
    }));
  });
  editor.querySelector('[data-deck-search]').addEventListener('input', event => {
    const query = event.target.value.trim().toLowerCase();
    let shown = 0;
    cards.forEach(card => {
      card.hidden = !(card.dataset.name + ' ' + card.dataset.element).toLowerCase().includes(query);
      if (!card.hidden) shown++;
    });
    editor.querySelector('[data-no-results]').hidden = shown > 0 || cards.length === 0;
  });
  render();
})();
