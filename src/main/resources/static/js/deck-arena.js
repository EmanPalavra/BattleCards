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
  const standardMin = Number(editor.dataset.standardMin);
  const output = editor.querySelector('[data-deck-total]');
  const status = editor.querySelector('[data-deck-status]');
  const meter = editor.querySelector('[data-deck-progress]');
  const selection = editor.querySelector('[data-deck-selection]');
  const save = editor.querySelector('[data-save-deck]');
  const controls = new Map(cards.map(card => [card, {
    input: card.querySelector('[data-quantity]'),
    minus: card.querySelector('[data-step="-1"]'),
    plus: card.querySelector('[data-step="1"]'),
    search: [card.dataset.name, card.dataset.element, card.dataset.type === 'MAGIC' ? 'spell magic' : card.dataset.type,
      card.dataset.role, card.dataset.effectCategory, card.dataset.effect].join(' ').toLowerCase()
  }]));
  const number = card => Number(controls.get(card).input.value) || 0;
  const total = () => cards.reduce((sum, card) => sum + number(card), 0);
  function render() {
    const count = total();
    let weighted = 0, monsters = 0, magic = 0, traps = 0, invalid = count > max;
    const curve = Array(3).fill(0);
    const affinities = new Map();
    let cheapMonsters = 0, expensive = 0, starters = 0;
    const chosen = document.createDocumentFragment();
    cards.forEach(card => {
      const { input, minus, plus } = controls.get(card);
      const copies = number(card);
      invalid ||= !Number.isInteger(copies) || copies < 0 || copies > Number(input.max);
      card.classList.toggle('selected', copies > 0);
      minus.disabled = copies <= 0;
      plus.disabled = copies >= Number(input.max) || count >= max;
      if (copies > 0) {
        if (card.dataset.type === "MONSTER") weighted += copies * Number(card.dataset.rank);
        const cost = Number(card.dataset.cost);
        if (card.dataset.type === "MONSTER" && cost >= 0 && cost <= 2) curve[cost] += copies;
        if (card.dataset.type === "MONSTER") {
          affinities.set(card.dataset.family, (affinities.get(card.dataset.family) || 0) + copies);
          if (cost === 0) cheapMonsters += copies;
          if (cost === 0) starters += copies;
          if (cost >= 1) expensive += copies;
        }
        if (card.dataset.type === "MONSTER") monsters += copies; else if (card.dataset.type === "MAGIC") magic += copies; else traps += copies;
        const item = document.createElement('li');
        const name = document.createElement('span');
        const qty = document.createElement('b');
        name.textContent = card.dataset.name;
        qty.textContent = '×' + copies;
        item.append(name, qty);
        chosen.append(item);
      }
    });
    if (!chosen.children.length) {
      const item = document.createElement('li'); item.textContent = 'Choose cards to fill your deck.'; chosen.append(item);
    }
    selection.replaceChildren(chosen);
    const peak = Math.max(1, ...curve);
    editor.querySelectorAll('[data-curve-cost]').forEach(column => {
      const n = curve[Number(column.dataset.curveCost)];
      column.querySelector('[data-curve-count]').textContent = n;
      column.querySelector('i').style.height = (100 * n / peak) + '%';
      column.setAttribute('aria-label', n + ' monsters requiring ' + column.dataset.curveCost + ' tributes');
    });
    const curveAdvice = editor.querySelector('[data-curve-advice]');
    curveAdvice.textContent = !count ? 'Include level 1–4 monsters for the opening turns.'
      : cheapMonsters < Math.ceil(monsters / 2) ? 'Few normal summon monsters: your opening hand may be slow.'
      : expensive > Math.ceil(monsters / 3) ? 'Heavy tribute finishers: include more starters and special summon enablers.'
      : magic + traps === 0 ? 'Consider a few Spell or Trap cards for tactical options.'
      : 'A flexible opening curve with room for support.';
    const sortedAffinities = [...affinities.entries()].sort((a, b) => b[1] - a[1]);
    editor.querySelector('[data-deck-affinity]').textContent = sortedAffinities.map(([name,n]) => name + ' ' + n).join(' · ') || 'No monsters selected';
    const main = sortedAffinities[0]?.[0];
    const hints = {Ember:'Ember Strike formations: Vanguard, Cinder Covenant, Forged Momentum, Ashen Ambush.',
      Tide:'Tide control: Search, Current Compass, Mist Gate and Riptide Bind share resources.',
      Hollow:'Hollow resource engine: Relay, Breach, Grave Lantern, Phantom Toll and Crypt Reversal.',
      Ironwood:'Ironwood formations: Anchor, Meditate, Verdant Bulwark, Thorn Rebirth and Rootsnare.'};
    editor.querySelector('[data-synergy-advice]').textContent = !main ? 'Matching allies enable formation effects.'
      : sortedAffinities[0][1] < Math.ceil(monsters / 2) ? 'Mixed deck: select independent effects and shared creature types.'
      : (hints[main] || 'Matching allies can enable formation effects.');
    output.textContent = count;
    meter.setAttribute('aria-valuenow', count);
    meter.querySelector('i').style.width = Math.max(0, Math.min(100, count / max * 100)) + '%';
    editor.querySelector('[data-deck-level]').textContent = monsters > 0 ? (weighted / monsters).toFixed(1) : '0';
    editor.querySelector('[data-deck-types]').textContent = monsters + ' / ' + magic + ' / ' + traps;
    const requiredMonsters = Math.max(4, Math.ceil(count / 2));
    const ready = !invalid && count >= min && monsters >= requiredMonsters;
    status.textContent = invalid ? 'Check card quantities or deck capacity.' : count < min ? 'Draft — ' + (min - count) + ' more cards needed' : monsters < requiredMonsters ? 'Draft — at least ' + requiredMonsters + ' monsters required' : 'Battle ready';
    status.classList.toggle('invalid', invalid);
    status.classList.toggle('ready', ready);
    editor.querySelector('[data-format-label]').textContent = count >= standardMin ? 'Full deck' : 'Compact deck';
    for (const [type,n] of [['monster',monsters],['magic',magic],['trap',traps]]) {
      editor.querySelector('[data-ratio-' + type + ']').style.width = (count > 0 ? 100 * n / count : 0) + '%';
    }
    const support = magic + traps, ratio = count ? support/count : 0;
    editor.querySelector('[data-ratio-advice]').textContent = !count ? 'Aim for about 65–75% monsters and 25–35% support.'
      : monsters < requiredMonsters ? 'Add monsters so your Spell and Trap cards have allies to support.'
      : ratio < .20 ? 'Few support cards: consider Spells for tempo and Traps for protection.'
      : ratio > .40 ? 'Support-heavy deck: your opening field may be less reliable.'
      : magic === 0 || traps === 0 ? 'Mix Spell and Trap cards to expand your tactical options.'
      : 'Balanced mix of creatures and tactical support.';
    let miss = 1;
    for(let i=0; i<4 && i<count; i++) miss *= Math.max(0, count-starters-i)/(count-i);
    editor.querySelector('[data-opening-chance]').textContent = count >= 4 && !invalid ? (100*(1-miss)).toFixed(0)+'%' : '—';
    save.disabled = invalid;
  }
  cards.forEach(card => {
    const { input } = controls.get(card);
    input.addEventListener('input', render);
    card.querySelectorAll('[data-step]').forEach(button => button.addEventListener('click', () => {
      const next = number(card) + Number(button.dataset.step);
      if (next >= 0 && next <= Number(input.max) && (next <= number(card) || total() < max)) input.value = next;
      if (Number(button.dataset.step) < 0 && number(card) > Number(input.max)) input.value = Math.max(0, next);
      render();
    }));
  });
  function filter() {
    const query = editor.querySelector('[data-deck-search]').value.trim().toLowerCase(), type = editor.querySelector('[data-deck-type]').value;
    const levelFilter = editor.querySelector('[data-deck-level-filter]')?.value;
    const [minLevel,maxLevel] = levelFilter ? levelFilter.split('-').map(Number) : [0,8];
    let shown = 0;
    cards.forEach(card => {
      const level = Number(card.dataset.rank);
      card.hidden = (type && card.dataset.type !== type)
        || (levelFilter && (level < minLevel || level > maxLevel))
        || !controls.get(card).search.includes(query);
      if (!card.hidden) shown++;
    });
    editor.querySelector('[data-no-results]').hidden = shown > 0 || cards.length === 0;
  }
  editor.querySelector('[data-deck-search]').addEventListener('input', filter);
  editor.querySelector('[data-deck-type]').addEventListener('change', filter);
  editor.querySelector('[data-deck-level-filter]')?.addEventListener('change', filter);
  render();
})();
