(() => {
  const sound = window.arenaSound;
  let root, selectedAttacker = null, selectedHand = null, drag = null, pointerDrag = null, suppressClick = 0, busy = false, skip = false;
  const q = (selector, scope = root) => scope?.querySelector(selector);
  const all = (selector, scope = root) => [...(scope?.querySelectorAll(selector) || [])];
  let pace = 'cinematic';
  try { pace = localStorage.getItem('battlecards-arena-pace') || 'cinematic'; } catch {}
  const paceFactor = () => ({cinematic: 1.15, standard: .8, fast: .36}[pace] || 1.15);
  const runningAnimations = new Set();
  async function waitForAnimation(animation, duration) {
    let timeout;
    try {
      await Promise.race([
        animation.finished.catch(() => {}),
        new Promise(resolve => { timeout = setTimeout(resolve, duration + 600); })
      ]);
    } finally {
      clearTimeout(timeout);
      if (animation.playState !== 'finished') animation.cancel();
    }
  }
  const wait = ms => new Promise(resolve => {
    const end = performance.now() + ms * paceFactor();
    const tick = () => skip || performance.now() >= end ? resolve() : setTimeout(tick, 40);
    tick();
  });
  function skipReplay() {
    skip = true;
    runningAnimations.forEach(animation => animation.cancel());
    sound?.stop();
  }
  document.addEventListener('visibilitychange', () => {
    if (document.hidden && busy) skipReplay();
  });
  const reduced = () => sound?.reduced() || matchMedia('(prefers-reduced-motion: reduce)').matches;
  function init() {
    root = document.querySelector('[data-arena-content]');
    if (!root) return;
    root.classList.add('arena-enhanced');
    all('[data-inspect-card]').forEach(btn => btn.hidden = false);
    for (const button of all('[data-select-attacker]')) {
      const field = button.closest('.warfront-zone');
      field.draggable = false; field.dataset.dragAttack = button.dataset.selectAttacker;
    }
    const hand = all('[data-hand-index],[data-tactic-index]').sort((a, b) =>
      Number(a.dataset.handIndex ?? a.dataset.tacticIndex) - Number(b.dataset.handIndex ?? b.dataset.tacticIndex));
    hand.forEach((card, index) => {
      const offset = index - (hand.length - 1) / 2;
      card.draggable = false;
      card.style.setProperty('--fan-index', index);
      card.style.setProperty('--fan-z', index + 2);
      card.style.setProperty('--fan-angle', `${offset * 3.8}deg`);
      card.style.setProperty('--fan-drop', `${Math.abs(offset) * 2.3}px`);
    });
    selectedHand = null; drag = null;
    const deck = q('#arena-deck'), composition = q('[data-deck-composition]');
    if (deck && composition) {
      const update = () => { composition.textContent = (deck.selectedOptions[0]?.dataset.composition || '').replace(/[{}]/g, '').replaceAll('=', ': '); };
      deck.addEventListener('change', update); update();
    }
    if (sound) {
      for (const [selector, name] of [['[data-arena-mute]', 'mute'], ['[data-arena-volume]', 'effects'], ['[data-arena-reduced]', 'reduced']]) {
        const field = q(selector); if (!field) continue;
        const range = field.type === 'range';
        if (range) field.value = sound.settings[name]; else field.checked = sound.settings[name];
        field.addEventListener(range ? 'input' : 'change', () => sound.set(name, range ? field.valueAsNumber : field.checked));
      }
    }
    const paceControl = q('[data-arena-pace]');
    if (paceControl) {
      paceControl.value = pace;
      paceControl.addEventListener('change', () => {
        pace = paceControl.value;
        try { localStorage.setItem('battlecards-arena-pace', pace); } catch {}
      });
    }
    selectedAttacker = null; clearAttack();
  }
  function text(selector, value) { const node = q(selector); if (node) node.textContent = value; }
  const handSelector = '[data-hand-index],[data-tactic-index]';
  function showHandDetail(card) {
    if (!card || busy || selectedAttacker !== null) return;
    const face = q('.trading-card', card), detail = q('[data-hand-detail]');
    if (!face || !detail) return;
    const monster = face.dataset.cardType === 'MONSTER';
    const rank = q('.card-rank', face)?.getAttribute('aria-label');
    const type = monster ? q('.card-classification strong', face)?.textContent : face.dataset.effectCategory;
    const rarity = q('.card-rarity', face)?.textContent.trim();
    text('[data-preview-heading]', 'Card details');
    text('[data-detail-name]', q('.card-name span', face)?.textContent);
    text('[data-detail-rarity]', rarity);
    q('[data-detail-rarity]').dataset.rarity = (rarity || '').toLowerCase().replaceAll(' ', '-');
    text('[data-detail-type]', [type, rank, monster ? face.dataset.effectCategory : ''].filter(Boolean).join(' · '));
    text('[data-detail-energy]', card.dataset.summonLabel || '');
    q('[data-detail-stats]').hidden = !monster;
    text('[data-detail-atk]', card.dataset.atk || '');
    text('[data-detail-def]', card.dataset.def || '');
    text('[data-detail-effect]', face?.dataset.fullEffect || q('.card-effect span', face)?.textContent || q('.card-description', face)?.textContent || '');
    const exchange = q('[data-cycle-form]');
    if (exchange) {
      exchange.hidden = !card.classList.contains('hand-selected');
      exchange.elements.handIndex.value = card.dataset.handIndex ?? card.dataset.tacticIndex;
    }
    detail.hidden = false;
    q('[data-preview-empty]').hidden = true;
  }
  function restoreHandDetail() {
    const detail = q('[data-hand-detail]');
    if (!detail) return;
    const selected = q('.hand-selected');
    if (selected && selectedAttacker === null && !busy) { showHandDetail(selected); return; }
    detail.hidden = true;
    text('[data-preview-heading]', 'Combat preview');
    const empty = q('[data-preview-empty]'), combat = q('[data-preview-info]');
    if (empty && combat) empty.hidden = !combat.hidden;
  }
  document.addEventListener('pointerover', event => {
    const card = event.target.closest?.(handSelector);
    if (root?.contains(card) && !card.contains(event.relatedTarget)) showHandDetail(card);
  });
  document.addEventListener('pointerout', event => {
    const card = event.target.closest?.(handSelector);
    if (root?.contains(card) && !card.contains(event.relatedTarget)) restoreHandDetail();
  });
  document.addEventListener('focusin', event => {
    const card = event.target.closest?.(handSelector);
    if (root?.contains(card)) showHandDetail(card);
  });
  document.addEventListener('focusout', event => {
    const card = event.target.closest?.(handSelector);
    if (root?.contains(card) && !card.contains(event.relatedTarget)) restoreHandDetail();
  });
  function previews() { return all('[data-preview-store] > div'); }
  function clearAttack() {
    selectedAttacker = null;
    all('[data-select-attacker]').forEach(btn => btn.setAttribute('aria-pressed', 'false'));
    all('[data-select-target]').forEach(btn => { btn.disabled = true; btn.setAttribute('aria-pressed', 'false'); });
    all('.is-targetable,.is-targeted,.is-selected').forEach(el => el.classList.remove('is-targetable', 'is-targeted', 'is-selected'));
    const info = q('[data-preview-info]'), empty = q('[data-preview-empty]'), confirm = q('[data-confirm-attack]');
    if (info) info.hidden = true; if (empty) { empty.hidden = false; empty.textContent = 'Select a ready attacker, then choose a target.'; } if (confirm) confirm.disabled = true;
    restoreHandDetail();
  }
  function chooseAttacker(btn) {
    const lane = btn.dataset.selectAttacker;
    clearHand(); clearAttack(); selectedAttacker = lane;
    btn.setAttribute('aria-pressed', 'true'); btn.closest('.warfront-zone')?.classList.add('is-selected');
    const available = previews().filter(p => p.dataset.lane === lane);
    for (const target of all('[data-select-target]')) {
      target.disabled = !available.some(p => p.dataset.target === target.dataset.selectTarget);
      if (!target.disabled) target.closest('.warfront-zone')?.classList.add('is-targetable');
    }
    text('[data-preview-empty]', 'Choose an opposing creature or the exposed rival core.');
    sound?.play('SELECT');
  }
  function chooseTarget(btn) {
    const p = previews().find(el => el.dataset.lane === selectedAttacker && el.dataset.target === btn.dataset.selectTarget);
    if (!p) return;
    const d = p.dataset;
    all('[data-select-target]').forEach(el => el.setAttribute('aria-pressed', String(el === btn)));
    all('.is-targeted').forEach(el => el.classList.remove('is-targeted'));
    btn.closest('.warfront-zone')?.classList.add('is-targeted');
    const info = q('[data-preview-info]'), empty = q('[data-preview-empty]'), form = q('[data-attack-form]');
    info.hidden = false; empty.hidden = true;
    text('[data-preview-title]', d.attacker + ' vs ' + d.defender);
    text('[data-preview-atk]', d.atk); text('[data-preview-stat-label]', d.statLabel); text('[data-preview-stat]', d.stat);
    text('[data-preview-outcome]', d.outcome); text('[data-preview-rival]', Number(d.rivalDamage) ? '-' + d.rivalDamage : '0'); text('[data-preview-player]', Number(d.playerDamage) ? '-' + d.playerDamage : '0');
    const list = q('[data-preview-mods]'); list.replaceChildren(...all('span', p).map(node => { const li = document.createElement('li'); li.textContent = node.textContent; return li; }));
    form.elements.lane.value = d.lane; form.elements.target.value = d.target; q('[data-confirm-attack]').disabled = false; sound?.play('SELECT');
  }
  function clearHand() {
    selectedHand = null;
    all('.warfront-hand-card,.tactic-hand-item').forEach(el => el.classList.remove('hand-selected'));
    all('.drop-ready,.drop-hover').forEach(el => el.classList.remove('drop-ready','drop-hover'));
    all('[data-pick-zone]').forEach(btn => {
      btn.disabled = !all('[data-hand-index][data-playable="true"]').some(card => summonZones(card).includes(Number(btn.dataset.pickZone)));
    });
    all('input[name="handIndex"][type="radio"]').forEach(el => el.checked = false);
    restoreHandDetail();
  }
  function summonZones(card) {
    try { return JSON.parse(card.dataset.zones || '[]'); } catch { return []; }
  }
  function chooseHand(card) {
    if (busy || !card) return false;
    if (card.dataset.playable !== 'true') {
      if (q('[data-cycle-form]')) {
        clearAttack(); clearHand();
        card.classList.add('hand-selected');
        selectedHand = { type: 'CYCLE', index: card.dataset.handIndex ?? card.dataset.tacticIndex };
      }
      showHandDetail(card); return false;
    }
    clearAttack(); clearHand();
    const tactic = card.hasAttribute('data-tactic-index');
    selectedHand = { type: tactic ? 'TACTIC' : 'DEPLOY', index: tactic ? card.dataset.tacticIndex : card.dataset.handIndex, kind: card.dataset.tacticKind };
    card.classList.add('hand-selected');
    showHandDetail(card);
    if (tactic) {
      all('[data-tactic-zone]:not(:disabled)')
        .forEach(btn => btn.closest('.arena-support-zone').classList.add('drop-ready'));
    } else {
      const radio = q('input[type="radio"]',card); if (radio) radio.checked = true;
      all('[data-pick-zone]').forEach(btn => {
        const valid = summonZones(card).includes(Number(btn.dataset.pickZone));
        btn.disabled = !valid;
        btn.closest('.warfront-zone').classList.toggle('drop-ready', valid);
      });
    }
    sound?.play('SELECT'); return true;
  }
  function deploySelected(zoneButton) {
    if (busy || selectedHand?.type !== 'DEPLOY' || !zoneButton || zoneButton.disabled) return;
    const form = q('[data-deploy-form]'), select = q('#deploy-lane');
    if (!form || !select) return;
    const card = q('[data-hand-index="' + selectedHand.index + '"]');
    const dialog = q('[data-placement-dialog]');
    if (!card || !dialog) return;
    select.value = zoneButton.dataset.pickZone;
    const data = card.dataset;
    text('[data-placement-zone]', 'Monster zone ' + (Number(select.value) + 1));
    text('[data-placement-name]', data.cardName);
    text('[data-placement-cost]', data.summonLabel + ' · Choose position.');
    text('[data-placement-attack]', Number(data.atk) + ' ATK');
    text('[data-placement-defense]', Number(data.def) + ' DEF');
    if (!summonZones(card).includes(Number(select.value))) return;
    const required = Number(data.cost || 0), picker = q('[data-tribute-picker]', dialog), options = q('[data-tribute-options]', dialog);
    picker.hidden = !required;
    options.replaceChildren();
    if (required) {
      all('.player-zone[data-occupied-name]').filter(z => z.dataset.occupiedName).forEach(zone => {
        const label = document.createElement('label'), input = document.createElement('input');
        input.type = 'checkbox'; input.value = zone.dataset.zone;
        input.checked = zone.dataset.zone === select.value;
        if (input.checked) input.disabled = true;
        label.append(input, document.createTextNode(zone.dataset.occupiedName + ' · Zone ' + (Number(zone.dataset.zone) + 1)));
        options.append(label);
        input.addEventListener('change', updateTributes);
      });
    }
    function updateTributes() {
      const chosen = all('input:checked', options), valid = chosen.length === required;
      form.elements.target.value = valid ? String(chosen.reduce((mask, input) => mask | (1 << Number(input.value)), 0)) : '-1';
      text('[data-tribute-status]', chosen.length + ' / ' + required + ' selected');
      all('[data-choose-stance]', dialog).forEach(btn => btn.disabled = !valid);
    }
    updateTributes();
    for (const preview of all('[data-placement-preview]', dialog)) {
      const visual = q('article', card)?.cloneNode(true);
      if (visual) {
        visual.querySelectorAll('button,[id]').forEach(node => {
          if (node.matches('button')) node.remove(); else node.removeAttribute('id');
        });
        visual.setAttribute('aria-hidden', 'true');
        preview.replaceChildren(visual);
      }
    }
    if (typeof dialog.showModal === 'function') dialog.showModal();
    else dialog.setAttribute('open', '');
    sound?.play('SELECT');
  }
  function confirmPlacement(stance) {
    const dialog = q('[data-placement-dialog]'), form = q('[data-deploy-form]');
    if (!dialog?.open || busy || !form || !['STRIKE','GUARD'].includes(stance) || form.elements.target.value === '-1') return;
    form.elements.stance.value = stance;
    dialog.close();
    form.requestSubmit();
  }
  function playSelected(zoneButton) {
    if (busy || selectedHand?.type !== 'TACTIC' || !zoneButton || zoneButton.disabled) return;
    const card = q('[data-tactic-index="' + selectedHand.index + '"]');
    const form = q('[data-tactic-form]',card);
    if (!form) return;
    form.elements.lane.value = zoneButton.dataset.tacticZone;
    const target = form.elements.target;
    if (target) {
      target.selectedIndex = 0;
      if (target.options.length > 1) {
        const dialog = q('[data-pulse-dialog]');
        if (dialog?.showModal) {
          const list = q('[data-magic-targets]', dialog);
          list.replaceChildren(...Array.from(target.options).map(option => {
            const button = document.createElement('button'); button.type = 'button'; button.className = 'button secondary';
            button.dataset.pulseTarget = option.value; button.textContent = option.textContent; return button;
          }));
          dialog.showModal(); return;
        }
      }
    }
    form.requestSubmit();
  }
  function droppable(event) {
    if (!drag || busy || !event.target) return null;
    if (drag.type === 'DEPLOY') return event.target.closest('.player-zone')?.querySelector('[data-pick-zone]:not(:disabled)');
    if (drag.type === 'TACTIC') {
      const btn = event.target.closest('.arena-support-zone')?.querySelector('[data-tactic-zone]:not(:disabled)');
      return btn || null;
    }
    if (drag.type === 'ATTACK') {
      return event.target.closest('.enemy-zone')?.querySelector('[data-select-target]:not(:disabled)') || event.target.closest('[data-select-target="-1"]:not(:disabled)');
    }
    return null;
  }
  // Pointer-based drag works with a mouse, touch or a pen. It avoids native
  // HTML drag cancellation on interactive card buttons and nested form fields.
  function removeDragGhost() {
    pointerDrag?.ghost?.remove();
    pointerDrag?.source?.classList.remove('dragging-card');
    all('.drop-hover').forEach(el => el.classList.remove('drop-hover'));
  }
  document.addEventListener('pointerdown', event => {
    if (!root?.contains(event.target) || busy || event.button !== 0 || event.target.closest('[data-inspect-card],input,select,.zone-actions')) return;
    const card = event.target.closest('[data-hand-index],[data-tactic-index]');
    const attacker = event.target.closest('[data-drag-attack]');
    const source = card?.dataset.playable === 'true' ? card : !card && attacker ? attacker : null;
    if (!source) return;
    pointerDrag = { source, card: !!card, id: event.pointerId, x: event.clientX, y: event.clientY, ghost: null, active: false };
  });
  document.addEventListener('pointermove', event => {
    const session = pointerDrag;
    if (!session || session.id !== event.pointerId || busy) return;
    if (!session.active) {
      if (Math.hypot(event.clientX - session.x, event.clientY - session.y) < 7) return;
      if (session.card) {
        if (!chooseHand(session.source)) { pointerDrag = null; return; }
        drag = { ...selectedHand };
      } else {
        const btn = q('[data-select-attacker]', session.source);
        if (!btn) { pointerDrag = null; return; }
        chooseAttacker(btn); drag = { type:'ATTACK', lane:btn.dataset.selectAttacker };
      }
      session.active = true;
      const visual = q('.trading-card,.tactic-card',session.source) || session.source;
      const rect = visual.getBoundingClientRect(), ghost = visual.cloneNode(true);
      ghost.classList.add('pointer-card-ghost'); ghost.removeAttribute('id');
      ghost.querySelectorAll('[id]').forEach(el => el.removeAttribute('id'));
      ghost.style.width = rect.width + 'px'; ghost.style.height = rect.height + 'px';
      ghost.setAttribute('aria-hidden','true'); document.body.append(ghost);
      session.ghost = ghost; session.source.classList.add('dragging-card');
      try { session.source.setPointerCapture(event.pointerId); } catch {}
    }
    event.preventDefault();
    session.ghost.style.left = event.clientX + 'px'; session.ghost.style.top = event.clientY + 'px';
    all('.drop-hover').forEach(el => el.classList.remove('drop-hover'));
    const target = droppable({target:document.elementFromPoint(event.clientX,event.clientY)});
    if (target) (target.closest('.warfront-zone,.arena-support-zone') || target).classList.add('drop-hover');
  }, {passive:false});
  document.addEventListener('pointerup', event => {
    const session = pointerDrag;
    if (!session || session.id !== event.pointerId) return;
    if (!session.active) { pointerDrag = null; return; }
    const hit = document.elementFromPoint(event.clientX,event.clientY);
    const target = hit ? droppable({target:hit}) : null, action = drag?.type;
    suppressClick = performance.now() + 250;
    removeDragGhost(); pointerDrag = null; drag = null;
    if (!target) return;
    event.preventDefault();
    if (action === 'DEPLOY') deploySelected(target);
    if (action === 'TACTIC') playSelected(target);
    if (action === 'ATTACK') chooseTarget(target);
  });
  document.addEventListener('pointercancel', () => { removeDragGhost(); pointerDrag = null; drag = null; });
  document.addEventListener('dragstart', event => { if (root?.contains(event.target)) event.preventDefault(); });
  function zone(side, lane, scope = root) { return q('[data-side="' + side + '"][data-zone="' + lane + '"]', scope); }
  const opposite = side => side === 'PLAYER' ? 'RIVAL' : 'PLAYER';
  function temporary(className, position, content) {
    const node = document.createElement('div'); node.className = className; node.style.left = position.x + 'px'; node.style.top = position.y + 'px'; if (content) node.textContent = content; document.body.append(node); return node;
  }
  function point(element) { if (!element) return null; const r = element.getBoundingClientRect(); return { x: r.left + r.width / 2, y: r.top + r.height / 2 }; }
  async function animate(node, frames, time) {
    let animation;
    try {
      if (node.animate && !skip && !reduced()) {
        animation = node.animate(frames, {duration: time * paceFactor(), easing: 'cubic-bezier(.18,.65,.25,1)', fill:'forwards'});
        runningAnimations.add(animation);
        await waitForAnimation(animation, time * paceFactor());
      }
    } catch {} finally { if (animation) runningAnimations.delete(animation); node.remove(); }
  }
  function color(element) {
    const e = (element || '').toLowerCase();
    return e.includes('ember') ? '#ff9764' : e.includes('tide') ? '#79d9f6' : e.includes('hollow') ? '#b49af6' : e.includes('ironwood') ? '#aad080' : '#e9c07d';
  }
  async function impact(target, event, message, duration = 340) {
    const position = point(target); if (!position || skip || reduced()) return;
    const fx = temporary('arena-impact', position); fx.style.setProperty('--fx', color(event.element));
    const tier = event.type === 'DEPLOY' ? event.audioTier : 'STANDARD';
    const intensity = { STANDARD: 8, REFINED: 12, POWERFUL: 18, LEGENDARY: 24 }[tier] || 12;
    if (event.type === 'DEPLOY') fx.classList.add('impact-' + (tier || 'STANDARD').toLowerCase());
    const label = message ? temporary('arena-fx-text' + (event.type === 'DAMAGE' ? ' damage' : ''), position, message) : null;
    const particles = Array.from({length: intensity}, (_, i) => {
      const spark = temporary('arena-fx-spark', position); spark.style.setProperty('--fx', color(event.element));
      const angle = i * Math.PI * 2 / intensity, length = (36 + (i % 3) * 25) * (tier === 'LEGENDARY' ? 1.6 : tier === 'POWERFUL' ? 1.25 : 1);
      return animate(spark, [{transform:'translate(-50%,-50%) scale(.2)',opacity:1},
        {transform:'translate(' + (Math.cos(angle)*length) + 'px,' + (Math.sin(angle)*length) + 'px) scale(.1)',opacity:0}],duration+120);
    });
    await Promise.all([animate(fx, [
      { transform: 'translate(-50%,-50%) scale(.15)', opacity: 0 },
      { transform: 'translate(-50%,-50%) scale(.62)', opacity: .98, offset: .27 },
      { transform: 'translate(-50%,-50%) scale(1.35)', opacity: 0 }], duration),
      label ? animate(label, [{ transform:'translate(-50%,-20%) scale(.78)',opacity:0 },{transform:'translate(-50%,-65%) scale(1.06)',opacity:1,offset:.25},{transform:'translate(-50%,-125%) scale(1)',opacity:0}], duration+180) : Promise.resolve(), ...particles]);
  }
  async function travel(card, destination, duration = 460, rotation = 0) {
    if (!card || !destination || skip || reduced()) return;
    const r = card.getBoundingClientRect(), p = point(destination); if (!p || !r.width) return;
    const clone = card.cloneNode(true); clone.classList.add('arena-fx-float'); clone.removeAttribute('id');
    clone.querySelectorAll('[id]').forEach(el => el.removeAttribute('id'));
    clone.querySelectorAll('button').forEach(el => el.remove());
    clone.style.cssText += ';left:' + r.left + 'px;top:' + r.top + 'px;width:' + r.width + 'px;height:' + r.height + 'px;';
    clone.setAttribute('aria-hidden', 'true'); document.body.append(clone);
    const dx = p.x - (r.left + r.width / 2), dy = p.y - (r.top + r.height / 2);
    await animate(clone, [{ transform:'translate(0,0) scale(1)',opacity:1 },
      {transform:'translate('+(dx*.48)+'px,'+(dy*.48-18)+'px) rotate(-8deg) scale(1.20)',opacity:1,offset:.46},
      {transform:'translate('+dx+'px,'+dy+'px) rotate('+rotation+'deg) scale(.88)',opacity:.88}],duration);
  }
  function pile(side, kind) { return q(`[data-pile-side="${side}"][data-pile-kind="${kind}"]`); }
  function changePileCount(node, change) {
    if (!node) return;
    const count = Math.max(0, Number(node.dataset.count) + change);
    node.dataset.count = count;
    node.classList.toggle('pile-empty', count === 0);
    q('[data-pile-count]', node).textContent = count;
    q('[data-pile-readable]', node).textContent = `${count} cards`;
  }
  async function drawFromPile(event) {
    const deck = pile(event.side, 'DECK'), card = q('.pile-top', deck);
    const destination = event.side === 'PLAYER' ? q('.hand-shelf') : q('.rival-hand');
    const r = card?.getBoundingClientRect(), target = point(destination);
    deck?.classList.add('pile-drawing');
    try {
      if (r?.width && target && !skip && !reduced()) {
        const ghost = document.createElement('span');
        ghost.className = 'arena-draw-ghost'; ghost.setAttribute('aria-hidden', 'true');
        Object.assign(ghost.style, {left:`${r.left}px`,top:`${r.top}px`,width:`${r.width}px`,height:`${r.height}px`});
        document.body.append(ghost);
        const x = target.x - r.left - r.width / 2, y = target.y - r.top - r.height / 2;
        await animate(ghost, [{transform:'translate(0,0) scale(1)',opacity:1},
          {transform:`translate(${x*.48}px,${y*.48-20}px) rotate(-12deg) scale(1.2)`,opacity:1,offset:.48},
          {transform:`translate(${x}px,${y}px) rotate(5deg) scale(.9)`,opacity:.35}],580);
      }
      changePileCount(deck, -Number(event.amount || 1));
    } finally { deck?.classList.remove('pile-drawing'); }
  }
  async function strikeEffect(source, target, event) {
    const from = point(source), to = point(target); if (!from || !to || skip || reduced()) return;
    const slash = temporary('arena-fx-slash',from);
    const dx = to.x-from.x, dy = to.y-from.y;
    const angle = Math.atan2(dy,dx)*180/Math.PI, length = Math.hypot(dx,dy);
    slash.style.width = length+'px'; slash.style.setProperty('--fx',color(event.element));
    await animate(slash,[{transform:'rotate('+angle+'deg) scaleX(.04)',opacity:0},
      {transform:'rotate('+angle+'deg) scaleX(1)',opacity:1,offset:.58},
      {transform:'rotate('+angle+'deg) scaleX(1.02)',opacity:0}],390);
  }
  async function banner(message, rival = false) {
    if (skip || reduced()) return;
    const node = temporary('arena-phase-banner'+(rival?' rival-banner':''),{x:innerWidth/2,y:innerHeight*.42},message);
    await animate(node,[{transform:'translate(-50%,-50%) scaleX(.7)',opacity:0},
      {transform:'translate(-50%,-50%) scaleX(1)',opacity:1,offset:.22},
      {transform:'translate(-50%,-50%) scaleX(1)',opacity:1,offset:.72},
      {transform:'translate(-50%,-50%) scaleX(1.06)',opacity:0}],690);
  }
  function updateHp(e, healing) {
    const hp = q('[data-hp-side="' + e.side + '"]'), meter = q('.hp-track i', hp), value = q('strong', hp);
    if (meter && value) {
      const [current,max] = value.textContent.split('/').map(Number);
      if (max > 0) {
        const next = healing ? Math.min(max,current+Number(e.amount)) : Math.max(0,current-Number(e.amount));
        meter.style.width = next*100/max+'%';
        value.textContent = next+' / '+max;
        hp.animate?.([{filter:'brightness(1.9)'},{filter:'brightness(1)'}],{duration:370*paceFactor()});
      }
    }
    return hp;
  }
  function eventCard(event) {
    const visual = document.createElement('div'); visual.className = 'arena-event-card';
    const art = document.createElement('span'); art.className = 'event-art artwork art-' + Number(event.artIndex);
    const name = document.createElement('strong'); name.textContent = event.cardName || 'Card';
    visual.append(art, name); return visual;
  }
  async function animateEvents(fresh, params) {
    const events = all('[data-battle-events] > div', fresh).map(el => el.dataset);
    if (!events.length) return;
    const soundType = e => ['RECALL','RETREAT','TRAP_MODE'].includes(e.type) ? 'EFFECT' : ['CYCLE','REDRAW'].includes(e.type) ? 'DRAW' : e.type === 'SUPPORT_BREAK' ? 'FALLEN' : e.type === 'RESULT' ? e.message.split(' ')[0] === 'DRAW' ? 'DRAW_RESULT' : e.message.split(' ')[0] : e.type;
    if (reduced()) {
      const main = events.find(e => e.type === 'RESULT') || events.find(e => ['ATTACK','DEPLOY','BLOCK','DAMAGE','MAGIC','TRAP_SET','TRAP_TRIGGER','HEAL'].includes(e.type));
      if (main) sound?.play(soundType(main), main.audioTier);
      return;
    }
    const toast = document.createElement('div'); toast.className = 'arena-playing-toast'; toast.setAttribute('role', 'status');
    const message = document.createElement('span'), button = document.createElement('button'); button.type = 'button'; button.textContent = 'Skip'; button.addEventListener('click', skipReplay); toast.append(message, button); document.body.append(toast);
        const isEndTurn = params.get('action') === 'END_TURN';
    root.classList.toggle('rival-replay', isEndTurn);
    const indicator = q('.turn-round > span');
    if (isEndTurn) {
      if (indicator) indicator.textContent = 'Rival turn';
      text('.board-ribbon > span:last-child','RIVAL TURN');
    }
    if (isEndTurn) { message.textContent = 'Opponent is taking their turn…'; await wait(550); }
    try {
      for (const e of events) {
        if (skip) break;
        if (e.type === 'ENERGY') continue;
        message.textContent = e.message;
        if (e.type !== 'DEPLOY') sound?.play(soundType(e), e.audioTier);
        const source = zone(e.side, e.lane);
        const supportSlot = q('[data-support-side="' + e.side + '"][data-support-index="' + e.lane + '"]');
        const freshZone = zone(e.side, e.lane, fresh);
        const target = Number(e.target) < 0 ? q('[data-hp-side="' + opposite(e.side) + '"]') : zone(opposite(e.side), e.target);
        if (e.type === 'DEPLOY') {
          const card = e.side === 'PLAYER' ? q('[data-hand-index="' + params.get('handIndex') + '"] article') : q('.rival-hand .card-back');
          if (card) await travel(card, source, 530, (e.side === 'PLAYER' && params.get('stance') === 'GUARD') || q('.is-guard',freshZone) ? -90 : 0);
          if (!skip) sound?.play('DEPLOY', e.audioTier);
          if (source) {
            const freshUnit = q('.warfront-unit', freshZone);
            const shown = freshUnit && q('.card-name',freshUnit)?.textContent.trim() === e.cardName ? freshUnit.cloneNode(true) : eventCard(e);
            source.replaceChildren(shown);
            source.classList.add('appearing-unit');
          }
          await impact(source, e, e.cardName, {STANDARD:390, REFINED:540, POWERFUL:720, LEGENDARY:940}[e.audioTier] || 540);
          source?.classList.remove('appearing-unit');
        } else if (e.type === 'MAGIC' || e.type === 'TRAP_SET' || e.type === 'TRAP_TRIGGER') {
          const kind = e.type === 'MAGIC' ? 'MAGIC' : 'TRAP';
          const slot = supportSlot;
          if ((e.type === 'MAGIC' || e.type === 'TRAP_SET') && params.get('action') === 'TACTIC' && e.side === 'PLAYER') {
            await travel(q('[data-tactic-index="' + params.get('handIndex') + '"] .trading-card'), slot, 400);
          }
          if (slot) {
            const card = e.type === 'TRAP_SET' && e.side === 'RIVAL' ? document.createElement('div') : eventCard(e);
            if (e.type === 'TRAP_SET' && e.side === 'RIVAL') { card.className = 'support-on-field hidden-trap'; const back = document.createElement('span'); back.className='card-back'; back.setAttribute('aria-hidden','true'); const label=document.createElement('small'); label.textContent='SET TRAP'; card.append(back,label); }
            slot.replaceChildren(card); slot.classList.add('appearing-unit');
          }
          if(e.type === 'TRAP_TRIGGER') await banner('TRAP ACTIVATED', e.side === 'RIVAL');
          await impact(slot || source, { ...e, element: kind === 'MAGIC' ? 'Tide' : 'Hollow' }, e.type === 'TRAP_TRIGGER' ? e.cardName : kind, 620);
          slot?.classList.remove('appearing-unit');
          if (e.type === 'TRAP_TRIGGER') slot?.replaceChildren();
        } else if (e.type === 'SUPPORT_BREAK') {
          if (supportSlot) {
            supportSlot.replaceChildren(eventCard(e));
            await impact(supportSlot, {...e, element:'Ember'}, 'Dispelled', 620);
            supportSlot.replaceChildren();
          }
        } else if (e.type === 'TRAP_MODE') {
          await impact(supportSlot, e, e.message.includes('armed') ? 'Armed' : 'Held', 260);
        } else if (e.type === 'REDRAW' || e.type === 'CYCLE') {
          await banner(e.type === 'REDRAW' ? 'NEW HAND' : 'CARD EXCHANGED', e.side === 'RIVAL');
        } else if (e.type === 'HEAL') {
          const hp = updateHp(e,true);
          await impact(hp, {...e,element:'Ironwood'}, '+' + e.amount,450);
        } else if (e.type === 'ATTACK') {
          await Promise.all([travel(q('.warfront-unit .trading-card',source),target,460),strikeEffect(source,target,e)]);
          await impact(target, e, 'Attack', 470);
        } else if (e.type === 'DAMAGE') {
          const hp = updateHp(e,false);
          await impact(hp, e, '-' + e.amount, 470);
        } else if (e.type === 'BLOCK') await impact(source, {...e,element:'Tide'}, 'DEFENDED',530);
        else if (['FALLEN','RETREAT','RECALL'].includes(e.type)) {
          const unit = q('.warfront-unit', source);
          const discard = pile(e.side, 'DISCARD');
          await travel(q('.trading-card', unit), discard, 380);
          changePileCount(discard, 1);
          if (unit?.animate) unit.animate([{ opacity: 1 }, { opacity: .15, transform: 'scale(.88)' }], { duration: 240, fill: 'forwards' });
          await impact(source, e, e.type === 'RECALL' ? 'Returned' : e.type === 'RETREAT' ? 'Withdrawn' : 'Fallen', 480); source?.replaceChildren();
        } else if (e.type === 'EFFECT') {
          const label = /searches/i.test(e.message) ? 'Search' : /recovers/i.test(e.message) ? 'Recovery' : /channels/i.test(e.message) ? 'Channel' : /rally/i.test(e.message) ? 'Rally' : /backlash/i.test(e.message) ? 'Backlash' : /pierce/i.test(e.message) ? 'Pierce' : 'Effect';
          await impact(source, e, label, label === 'Effect' ? 230 : 340);
        }
        else if (e.type === 'STANCE') {
          const oldUnit = q('.warfront-unit',source), newUnit = q('.warfront-unit',freshZone);
          if (oldUnit && newUnit) {
            const art = q('.unit-card-wrap article',oldUnit), guard = newUnit.classList.contains('is-guard');
            if (art && !skip) {
              const a = art.animate([{transform:'translate(-50%,-50%) rotate('+(guard?0:-90)+'deg)'},{transform:'translate(-50%,-50%) rotate('+(guard?-90:0)+'deg)'}],{duration:400*paceFactor(),fill:'forwards'});
              runningAnimations.add(a); try { await waitForAnimation(a, 400 * paceFactor()); } catch {} finally {runningAnimations.delete(a);}
            }
            oldUnit.replaceWith(newUnit.cloneNode(true));
          }
          await impact(source,e,'Position changed',300);
        }
        else if (e.type === 'RESULT') await banner(e.message.split(' ')[0].toUpperCase());
        else if (e.type === 'PHASE') {
          if (indicator) indicator.textContent = e.side === 'RIVAL' ? 'Rival turn' : 'Your turn';
          text('.board-ribbon > span:last-child',e.side === 'RIVAL' ? 'RIVAL TURN' : 'YOUR TURN');
          root.classList.toggle('rival-replay',e.side === 'RIVAL');
          const phase = e.message.match(/(draw|deployment|battle|end) phase/i)?.[1];
          const steps = all('.phase-steps li');
          const activeStep = steps.findIndex(li => li.dataset.phase.toLowerCase() === phase?.toLowerCase());
          if (activeStep >= 0) steps.forEach((li, index) => {
            const current = index === activeStep;
            li.classList.toggle('current', current);
            li.classList.toggle('complete', index < activeStep);
            if (current) li.setAttribute('aria-current', 'step'); else li.removeAttribute('aria-current');
          });
          if (phase) await banner(phase.toUpperCase()+' PHASE',e.side==='RIVAL'); else await wait(260);
        }
        else if (e.type === 'DRAW') await drawFromPile(e);
        else if (e.type === 'UNDO') await wait(220);
        if (isEndTurn && !skip && ['ATTACK','DEPLOY','TRAP_SET','MAGIC','FALLEN','RETREAT','RECALL','DAMAGE'].includes(e.type)) await wait(250);
      }
    } finally { toast.remove(); root.classList.remove('rival-replay'); }
  }
  document.addEventListener('click', event => {
    if (!root || !root.contains(event.target)) return;
    if (performance.now() < suppressClick && !event.target.closest('[data-placement-dialog]')) { event.preventDefault(); event.stopPropagation(); return; }
    const btn = event.target.closest('button');
    if (btn?.matches('[data-skip-animations]')) { skipReplay(); return; }
    if (busy) { if (btn) event.preventDefault(); return; }
    sound?.unlock();
    if (btn?.matches('[data-open-ability]')) {
      const form = btn.closest('[data-ability-form]'), dialog = q('[data-ability-dialog]');
      if (!form || !dialog?.showModal) return;
      dialog.dataset.lane = form.dataset.abilityLane;
      q('[data-ability-title]', dialog).textContent = form.dataset.abilityName;
      q('[data-ability-description]', dialog).textContent = form.dataset.abilityRule;
      q('[data-ability-cost-label]', dialog).textContent = 'Cost: ' + form.dataset.abilityCost + ' HP · This monster cannot attack this turn';
      q('[data-ability-targets]', dialog).replaceChildren(...Array.from(form.elements.target.options).map(option => {
        const button = document.createElement('button');
        button.type = 'button'; button.className = 'button secondary';
        button.dataset.abilityTarget = option.value; button.textContent = option.textContent;
        return button;
      }));
      dialog.showModal();
      return;
    }
    if (btn?.matches('[data-ability-cancel]')) { q('[data-ability-dialog]')?.close(); return; }
    if (btn?.matches('[data-ability-target]')) {
      const dialog = q('[data-ability-dialog]');
      const form = q('[data-ability-form][data-ability-lane="' + dialog.dataset.lane + '"]');
      if (form?.elements.target) {
        form.elements.target.value = btn.dataset.abilityTarget;
        dialog.close(); form.requestSubmit();
      }
      return;
    }
    if (btn?.matches('[data-pulse-cancel]')) { q('[data-pulse-dialog]')?.close(); return; }
    if (btn?.matches('[data-pulse-target]')) {
      const form = q('[data-tactic-index="' + selectedHand?.index + '"] [data-tactic-form]');
      if (form?.elements.target) {
        form.elements.target.value = btn.dataset.pulseTarget;
        q('[data-pulse-dialog]')?.close(); form.requestSubmit();
      }
      return;
    }
    if (btn?.matches('[data-choose-stance]')) { confirmPlacement(btn.dataset.chooseStance); return; }
    if (btn?.matches('[data-placement-cancel]')) { q('[data-placement-dialog]')?.close(); return; }
    if (btn?.matches('[data-select-attacker]')) chooseAttacker(btn);
    else if (btn?.matches('[data-select-target]')) chooseTarget(btn);
    else if (btn?.matches('[data-cancel-attack]')) clearAttack();
    else if (btn?.matches('[data-pick-zone]')) {
      if (selectedHand?.type === 'DEPLOY') deploySelected(btn);
      else {
        const select = q('#deploy-lane'); if (select) select.value = btn.dataset.pickZone;
        text('[data-preview-empty]', 'Choose a summonable monster from your hand, then select a zone.');
      }
    } else if (btn?.matches('[data-tactic-zone]')) playSelected(btn);
    else if (event.target.closest('[data-select-tactic]') && !btn?.matches('[data-inspect-card]')) chooseHand(event.target.closest('[data-tactic-index]'));
    else if (!btn?.matches('[data-inspect-card]') && !event.target.closest('button[type="submit"]')) {
      const card = event.target.closest('[data-hand-index]');
      if (card) chooseHand(card);
    }
  });
  document.addEventListener('keydown', event => {
    if (!root?.contains(event.target) || busy || !['Enter',' '].includes(event.key)) return;
    if (event.target.matches('[data-hand-index]')) { event.preventDefault(); chooseHand(event.target); return; }
    const card = event.target.closest('[data-select-tactic]');
    if (card && event.target === card) { event.preventDefault(); chooseHand(card.closest('[data-tactic-index]')); }
  });
  document.addEventListener('submit', async event => {
    const form = event.target;
    if (!form.matches('[data-arena-action]') || !root || !root.contains(form)) return;
    event.preventDefault(); if (busy) return;
    if (event.submitter?.hasAttribute('data-concede') && !confirm('Surrender this duel?')) return;
    busy = true; skip = false; root.classList.add('arena-busy'); root.setAttribute('aria-busy', 'true');
    // Read the attribute, not form.action: a named action input masks that DOM property.
    const endpoint = form.getAttribute('action');
    const params = new URLSearchParams(new FormData(form));
    if (event.submitter?.name) params.set(event.submitter.name, event.submitter.value);
    const revision = q('[data-revision]')?.dataset.revision;
    const controller = new AbortController();
    const timeout = setTimeout(() => controller.abort(), 20000);
    try {
      void sound?.unlock();
      const res = await fetch(endpoint, { method: 'POST', body: params, credentials: 'same-origin',
        headers: { 'Accept': 'text/html', 'X-BattleCards-Fragment': 'arena-update' }, signal: controller.signal });
      const doc = new DOMParser().parseFromString(await res.text(), 'text/html');
      clearTimeout(timeout);
      const fresh = q('[data-arena-content]', doc);
      if (!res.ok || !fresh) {
        if (res.redirected && new URL(res.url).pathname.endsWith('/login')) location.assign(res.url);
        else {
          text('[data-preview-empty]', 'The battle request could not be completed. Reload the arena and try again.');
          const notice = document.createElement('p'); notice.className = 'notice error'; notice.setAttribute('role','alert');
          notice.textContent = 'Battle request failed (' + res.status + '). Refresh the arena before trying again.';
          q('.messages')?.replaceChildren(notice);
        }
        return;
      }
      if (q('[data-revision]', fresh)?.dataset.revision !== revision) await animateEvents(fresh, params);
      root.replaceWith(fresh);
      const oldWallet = document.querySelector('.wallet'), newWallet = doc.querySelector('.wallet');
      if (oldWallet && newWallet) oldWallet.replaceWith(newWallet);
      if (res.url && new URL(res.url).origin === location.origin) history.replaceState(null, '', res.url);
      init();
    } catch (error) {
      // A request may already have succeeded; refreshing is safer than resubmitting it.
      location.reload();
    } finally { clearTimeout(timeout); busy = false; skip = false; root?.classList.remove('arena-busy'); root?.removeAttribute('aria-busy'); }
  });
  init();
})();
