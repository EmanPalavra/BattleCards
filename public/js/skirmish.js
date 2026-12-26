(() => {
  const form = document.querySelector('[data-arena-form]');
  if (!form) return;
  const budget = Number(form.dataset.budget);
  const slots = Array.from(form.querySelectorAll('select[name="cardIds"]'));
  const output = form.querySelector('[data-deployment]');

  function update() {
    let total = 0;
    slots.forEach(slot => {
      const card = slot.selectedOptions[0];
      const hint = slot.closest('fieldset').querySelector('[data-effect-hint]');
      total += Number(card.dataset.level || 0);
      hint.textContent = card.value ? card.dataset.effect || 'Standard Monster' : '';
      hint.hidden = !hint.textContent;
    });
    output.value = `Deployment ${total} / ${budget}`;
    output.classList.toggle('arena-over-budget', total > budget);
  }

  output.hidden = false;
  slots.forEach(slot => slot.addEventListener('change', update));
  update();
})();
