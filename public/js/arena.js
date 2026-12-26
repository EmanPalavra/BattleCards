(() => {
  const form = document.querySelector('[data-arena-quick-form]');
  if (!form) return;

  const selects = Array.from(form.querySelectorAll('[data-arena-select]'));
  const submitBtn = form.querySelector('[data-arena-submit]');
  let submitting = false;

  function syncOptions() {
    const selected = new Set(selects.map((s) => s.value).filter(Boolean));
    selects.forEach((select) => {
      Array.from(select.options).forEach((opt) => {
        if (!opt.value) return;
        opt.disabled = opt.value !== select.value && selected.has(opt.value);
      });
    });
  }

  function updateHint(index) {
    const select = form.querySelector(`[data-arena-select="${index}"]`);
    const hidden = form.querySelector(`[data-stance-hidden="${index}"]`);
    const hint = form.querySelector(`[data-matchup-hint="${index}"]`);
    if (!select || !hidden || !hint) return;
    const opt = select.selectedOptions[0];
    if (!opt || !opt.value) {
      hint.textContent = '';
      return;
    }
    const stance = hidden.value === 'DEF' ? 'DEF' : 'ATK';
    const playerStat = Number(stance === 'ATK' ? opt.dataset.atk : opt.dataset.def);
    const aiStat = Number(stance === 'ATK' ? hint.dataset.aiDef : hint.dataset.aiAtk);
    const vsLabel = stance === 'ATK' ? 'AI DEF' : 'AI ATK';
    const edge = playerStat > aiStat ? 'Winning matchup' : (playerStat < aiStat ? 'Tough matchup' : 'Even tie');
    hint.textContent = `Your ${stance} (${playerStat}) vs ${vsLabel} (${aiStat}) · ${edge}`;
  }

  selects.forEach((select) => {
    const idx = select.dataset.arenaSelect;
    select.addEventListener('change', () => {
      syncOptions();
      updateHint(idx);
    });
    updateHint(idx);
  });

  form.querySelectorAll('[data-stance-radio]').forEach((radio) => {
    const idx = radio.dataset.stanceRadio;
    radio.addEventListener('change', () => {
      const hidden = form.querySelector(`[data-stance-hidden="${idx}"]`);
      if (hidden && radio.checked) {
        hidden.value = radio.value;
        updateHint(idx);
      }
    });
  });

  syncOptions();

  form.addEventListener('submit', (event) => {
    if (submitting) {
      event.preventDefault();
      return;
    }
    submitting = true;
    if (submitBtn) {
      submitBtn.disabled = true;
      submitBtn.textContent = 'Fighting battle…';
    }
  });
})();
