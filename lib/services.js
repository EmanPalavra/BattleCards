import crypto from 'node:crypto';
import {
  CARD_DESIGNS,
  COLLECTION_MILESTONES,
  PACK_COVERS,
  PACK_COVER_BY_NAME,
  RARITIES,
  RARITY_BY_NAME,
  SALVAGE_VALUES,
  STANCE_BY_NAME,
  coverWeight,
  elementFamilyKey,
  elementFamilyLabel,
  enrichPack
} from './domain.js';
import {
  cardsRepo,
  historyRepo,
  inventoryRepo,
  packsRepo,
  usersRepo
} from './store.js';

const BASIS_POINTS = 10000;
const INT_MAX = 2147483647;
export const FAVORITE_LIMIT = 5;
export const SKIRMISH_TEAM_SIZE = 3;
export const SKIRMISH_BUDGET = 11;
export const DAILY_CLAIM_AMOUNT = 250;
export const ARENA_TEAM_SIZE = 3;
export const ARENA_DAILY_LIMIT = 5;
export const ARENA_REWARDS = { win: 75, draw: 25, loss: 10 };

export function utcDateString(date = new Date()) {
  return date.toISOString().slice(0, 10);
}

export function nextUtcMidnightIso(date = new Date()) {
  const next = new Date(Date.UTC(date.getUTCFullYear(), date.getUTCMonth(), date.getUTCDate() + 1, 0, 0, 0, 0));
  return next.toISOString();
}

export function getDailyClaimStatus(user) {
  const now = new Date();
  const today = utcDateString(now);
  const lastClaim = user?.lastDailyClaimAt ? new Date(user.lastDailyClaimAt) : null;
  const claimedToday = Boolean(lastClaim && !Number.isNaN(lastClaim.getTime()) && utcDateString(lastClaim) === today);
  return {
    claimedToday,
    amount: DAILY_CLAIM_AMOUNT,
    lastDailyClaimAt: user?.lastDailyClaimAt || null,
    nextClaimAt: nextUtcMidnightIso(now)
  };
}

export function getArenaStatus(user) {
  const now = new Date();
  const today = utcDateString(now);
  if (user && user.lastBattleResetAt !== today) {
    user.dailyBattlesUsed = 0;
    user.lastBattleResetAt = today;
  }
  const used = user ? (user.dailyBattlesUsed || 0) : 0;
  return {
    used,
    limit: ARENA_DAILY_LIMIT,
    remaining: Math.max(0, ARENA_DAILY_LIMIT - used),
    resetAt: nextUtcMidnightIso(now),
    rewards: ARENA_REWARDS
  };
}

export function getSalvageValue(card) {
  const rarityKey = typeof card.rarity === 'string' ? card.rarity : card.rarity?.name;
  return SALVAGE_VALUES[rarityKey] || 10;
}

function parsePremiumOdds() {
  const raw = process.env.PREMIUM_SLOT_WEIGHTS || '7000,1700,800,300,165,35';
  const values = raw.split(',').map((s) => Number(s.trim()));
  const tiers = RARITIES.slice(1);
  if (values.length !== tiers.length || values.some((w) => !Number.isInteger(w) || w < 0) || values.reduce((a, b) => a + b, 0) !== BASIS_POINTS) {
    const fallback = [7000, 1700, 800, 300, 165, 35];
    return tiers.map((rarity, i) => ({
      rarity,
      weight: fallback[i],
      percent: String(Number((fallback[i] / 100).toFixed(2)))
    }));
  }
  return tiers.map((rarity, i) => ({
    rarity,
    weight: values[i],
    percent: String(Number((values[i] / 100).toFixed(2)))
  }));
}

export const PREMIUM_ODDS = parsePremiumOdds();

export function buildPool(cover, catalogue) {
  const candidates = new Map();
  for (const card of catalogue) {
    const weight = coverWeight(cover, card);
    if (weight === 0) continue;
    const design = card.designIndex != null ? CARD_DESIGNS.get(card.designIndex) : null;
    const affinity = weight === 12 ? 'Featured' : weight === 8 ? 'Related' : weight === 4 ? 'General' : 'Cross-theme';
    const entry = {
      card,
      weight,
      affinity,
      exclusive: Boolean(design && design.exclusive.size > 0),
      featured: Boolean(design && design.artIndex === cover.featuredArtIndex)
    };
    const key = card.rarity.name;
    if (!candidates.has(key)) candidates.set(key, []);
    candidates.get(key).push(entry);
  }

  const totals = new Map();
  for (const [tier, list] of candidates.entries()) {
    totals.set(tier, list.reduce((sum, e) => sum + e.weight, 0));
  }

  return {
    get entries() {
      const result = [];
      for (const list of candidates.values()) {
        for (const entry of list) {
          if (entry.card.rarity.name === 'COMMON' || PREMIUM_ODDS.some((odd) => odd.rarity.name === entry.card.rarity.name && odd.weight > 0)) {
            result.push(entry);
          }
        }
      }
      return result;
    },
    missingTiers(count) {
      const missing = [];
      if (count > 1 && !totals.has('COMMON')) missing.push(RARITY_BY_NAME.COMMON);
      for (const odd of PREMIUM_ODDS) {
        if (odd.weight > 0 && !totals.has(odd.rarity.name)) missing.push(odd.rarity);
      }
      return missing;
    },
    draw(count) {
      if (count < 1 || this.missingTiers(count).length > 0) {
        throw new Error('This booster is temporarily unavailable because its card pool is incomplete.');
      }
      const drawCard = (rarityName) => {
        const list = candidates.get(rarityName);
        let roll = crypto.randomInt(totals.get(rarityName));
        for (const entry of list) {
          roll -= entry.weight;
          if (roll < 0) return entry.card;
        }
        return list[list.length - 1].card;
      };
      const drawRarity = () => {
        let roll = crypto.randomInt(BASIS_POINTS);
        for (const odd of PREMIUM_ODDS) {
          roll -= odd.weight;
          if (roll < 0) return odd.rarity.name;
        }
        return PREMIUM_ODDS[PREMIUM_ODDS.length - 1].rarity.name;
      };
      const cards = [];
      for (let slot = 1; slot < count; slot++) {
        cards.push(drawCard('COMMON'));
      }
      cards.push(drawCard(drawRarity()));
      return cards;
    }
  };
}

export function paginate(items, pageNumber, pageSize) {
  const safeSize = Math.max(1, pageSize);
  const totalElements = items.length;
  const totalPages = Math.max(1, Math.ceil(totalElements / safeSize));
  const number = Math.max(0, Math.min(Number.isFinite(pageNumber) ? Math.floor(pageNumber) : 0, totalPages - 1));
  const start = number * safeSize;
  const content = items.slice(start, start + safeSize);
  return {
    content,
    number,
    size: safeSize,
    totalElements,
    totalPages: totalElements === 0 ? 0 : totalPages,
    hasPrevious: () => number > 0,
    hasNext: () => number + 1 < totalPages
  };
}

export function filterCards({ query = '', rarity = '', element = '', includeRetired = false }) {
  const q = String(query || '').trim().toLowerCase();
  const r = String(rarity || '').trim();
  const el = element ? elementFamilyKey(element) : '';
  return cardsRepo.findAll({ includeRetired })
    .filter((card) => {
      if (q && !card.name.toLowerCase().includes(q)) return false;
      if (r && card.rarity.name !== r) return false;
      if (el && card.elementFamilyKey !== el) return false;
      return true;
    })
    .sort((a, b) => a.artIndex - b.artIndex || a.name.localeCompare(b.name));
}

export function getOverview(username) {
  const activeCards = cardsRepo.findActive();
  const total = activeCards.length;
  const unique = inventoryRepo.countActiveOwned(username);
  const copies = inventoryRepo.totalCopies(username);
  const percent = total === 0 ? 0 : Math.round((100 * unique) / total);
  const featuredPacks = packsRepo.findActive()
    .sort((a, b) => a.cover.ordinal - b.cover.ordinal || a.id - b.id)
    .slice(0, 4);
  const featuredCards = activeCards
    .slice()
    .sort((a, b) => a.artIndex - b.artIndex || a.name.localeCompare(b.name))
    .slice(0, 4);
  return { unique, total, copies, percent, featuredPacks, featuredCards };
}

export function getCatalogue(username, query = '', rarity = '', element = '', page = 0) {
  const q = String(query || '').trim();
  let selectedRarity = String(rarity || '').trim();
  if (selectedRarity && RARITY_BY_NAME[selectedRarity]) {
    selectedRarity = RARITY_BY_NAME[selectedRarity].name;
  }
  const selectedElement = element ? elementFamilyKey(element) : '';
  const filtered = filterCards({ query: q, rarity: selectedRarity, element: selectedElement, includeRetired: false });
  const cardPage = paginate(filtered, Number(page) || 0, 24);
  const owned = inventoryRepo.findQuantities(username, cardPage.content.map((c) => c.id));
  const elementsMap = new Map();
  for (const card of cardsRepo.findActive()) {
    const key = elementFamilyKey(card.element);
    if (!elementsMap.has(key)) {
      elementsMap.set(key, elementFamilyLabel(card.element));
    }
  }
  const elements = Array.from(elementsMap.entries()).sort((a, b) => a[0].localeCompare(b[0]));
  return { cardPage, owned, elements, q, selectedRarity, selectedElement };
}

export function getComparison(attackerId, defenderId) {
  const cards = cardsRepo.findActive().sort((a, b) => a.name.localeCompare(b.name));
  if (!attackerId || !defenderId) {
    return { cards, attacker: null, defender: null, difference: 0, result: null, error: null };
  }
  const attacker = cardsRepo.findActiveById(attackerId);
  const defender = cardsRepo.findActiveById(defenderId);
  if (!attacker || !defender) {
    return { cards, attacker: null, defender: null, difference: 0, result: null, error: 'Choose two cards from the current catalogue.' };
  }
  const diff = attacker.attack - defender.defense;
  const result = diff > 0 ? 'Attack breaks through' : diff < 0 ? 'Defense holds' : 'Stalemate';
  return { cards, attacker, defender, difference: Math.abs(diff), result, error: null };
}

export function getShop() {
  const available = packsRepo.findActive().sort((a, b) => a.cover.ordinal - b.cover.ordinal || a.id - b.id);
  const catalogue = cardsRepo.findActive();
  const pools = {};
  for (const pack of available) {
    pools[pack.id] = buildPool(pack.cover, catalogue);
  }
  return {
    packs: available,
    previewCards: catalogue,
    pools,
    premiumOdds: PREMIUM_ODDS,
    purchaseKey: crypto.randomUUID()
  };
}

export function computeMilestones(user, ownedCards, catalogue) {
  const activeCount = ownedCards.filter((c) => !c.retired).length;
  const astral = ownedCards.some((c) => c.rarity.name === 'ASTRAL_RARE') ? 1 : 0;
  const editionIds = new Set();
  for (const card of catalogue) {
    if (!card.retired && card.designIndex != null && card.designIndex >= 6 && CARD_DESIGNS.has(card.designIndex)) {
      editionIds.add(card.id);
    }
  }
  const editionOwned = ownedCards.filter((c) => editionIds.has(c.id)).length;
  const flags = user.milestoneFlags || 0;
  const progress = (milestone, count, goal) => ({
    milestone,
    count: Math.min(count, goal),
    goal,
    awarded: (flags & milestone.flag) !== 0,
    complete: goal > 0 && count >= goal
  });
  return [
    progress(COLLECTION_MILESTONES[0], activeCount, 10),
    progress(COLLECTION_MILESTONES[1], activeCount, 35),
    progress(COLLECTION_MILESTONES[2], astral, 1),
    progress(COLLECTION_MILESTONES[3], editionOwned, editionIds.size)
  ];
}

export function claimDailyCoins(username) {
  const user = usersRepo.findByUsername(username);
  if (!user) {
    const err = new Error('Account not found.');
    err.status = 404;
    throw err;
  }
  const status = getDailyClaimStatus(user);
  if (status.claimedToday) {
    const err = new Error('Daily reward already claimed today. Come back after 00:00 UTC.');
    err.status = 429;
    throw err;
  }
  if (user.coins > INT_MAX - DAILY_CLAIM_AMOUNT) {
    const err = new Error(`Your wallet cannot hold another ${DAILY_CLAIM_AMOUNT} coins.`);
    err.status = 400;
    throw err;
  }
  user.coins += DAILY_CLAIM_AMOUNT;
  user.lastDailyClaimAt = new Date().toISOString();
  return {
    amount: DAILY_CLAIM_AMOUNT,
    balance: user.coins,
    nextClaimAt: nextUtcMidnightIso()
  };
}

export function openPack(username, packId, purchaseKey) {
  const user = usersRepo.findByUsername(username);
  if (!user) throw new Error('Account not found.');
  const uuidRegex = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
  if (!purchaseKey || !uuidRegex.test(String(purchaseKey))) {
    throw new Error('Invalid purchase token. Reload the shop and try again.');
  }
  if (historyRepo.existsByAccountIdAndRequestKey(user.id, purchaseKey)) {
    throw new Error('This purchase was already processed. Check your opening history.');
  }
  const rawPack = packsRepo.findById(packId);
  if (!rawPack) throw new Error('Pack not found.');
  const pack = enrichPack(rawPack);
  if (pack.retired) throw new Error('This pack is no longer on sale.');
  const catalogue = cardsRepo.findActive();
  const drawnCards = buildPool(pack.cover, catalogue).draw(pack.cardCount);
  if (pack.price < 0 || pack.price > user.coins) {
    throw new Error('Not enough coins.');
  }
  user.coins -= pack.price;
  const pulls = drawnCards.map((card) => {
    const res = inventoryRepo.addCard(user.id, card.id);
    return { card, newCard: res.isNew, copies: res.quantity };
  });
  const ownedCards = inventoryRepo.findCollection(username).map((e) => e.card);
  const rewards = [];
  for (const m of computeMilestones(user, ownedCards, catalogue)) {
    if (m.complete && !m.awarded && user.coins <= INT_MAX - m.milestone.coins) {
      user.coins += m.milestone.coins;
      user.milestoneFlags |= m.milestone.flag;
      rewards.push(m.milestone);
    }
  }
  historyRepo.save(user.id, pack.name, drawnCards, pack.price, purchaseKey);
  const newCount = pulls.filter((p) => p.newCard).length;
  return { pack, opening: { pulls, rewards, newCount } };
}

export function getAlbum(user) {
  const entries = inventoryRepo.findCollection(user.username);
  const catalogue = cardsRepo.findActiveOrOwned(user.username);
  const quantities = new Map(entries.map((e) => [e.card.id, e.quantity]));
  const packSources = new Map();
  const available = packsRepo.findActive().sort((a, b) => a.cover.ordinal - b.cover.ordinal || a.name.localeCompare(b.name));
  for (const pack of available) {
    const pool = buildPool(pack.cover, catalogue);
    if (pack.cardCount < 1 || pool.missingTiers(pack.cardCount).length > 0) continue;
    for (const entry of pool.entries) {
      const card = entry.card;
      if (quantities.has(card.id) || (pack.cardCount === 1 && card.rarity.name === 'COMMON')) continue;
      if (!packSources.has(card.id)) packSources.set(card.id, []);
      packSources.get(card.id).push(pack);
    }
  }
  const bySet = new Map();
  const sortedCatalogue = catalogue.slice().sort((a, b) => a.artIndex - b.artIndex || a.name.localeCompare(b.name));
  for (const card of sortedCatalogue) {
    if (!bySet.has(card.setCode)) bySet.set(card.setCode, []);
    bySet.get(card.setCode).push({
      card,
      quantity: quantities.get(card.id) || 0,
      sources: packSources.get(card.id) || []
    });
  }
  const setNames = { FE: 'First Edition', 'FE-X': 'First Edition Expansion', OR: 'Origins' };
  const album = Array.from(bySet.entries())
    .sort((a, b) => a[0].localeCompare(b[0]))
    .map(([code, cards]) => ({
      code,
      name: setNames[code] || code,
      cards,
      collected: cards.filter((x) => x.quantity > 0).length,
      archived: cards.every((x) => x.card.retired)
    }));
  const milestones = computeMilestones(user, entries.map((e) => e.card), catalogue);
  return { entries, album, milestones };
}

export function getShowcase(username) {
  const user = usersRepo.findByUsername(username);
  const ownedList = inventoryRepo.findCollection(username).map((e) => e.card);
  const ownedById = new Map(ownedList.map((c) => [c.id, c]));
  const favorites = (user?.favoriteCardIds || [])
    .map((id) => ownedById.get(id))
    .filter(Boolean);
  return { favorites, owned: ownedList };
}

export function saveFavorites(username, submittedIds) {
  const user = usersRepo.findByUsername(username);
  if (!user) throw new Error('Account not found.');
  const ids = submittedIds.map((v) => String(v || '').trim()).filter(Boolean).map(Number);
  if (ids.some((id) => !Number.isInteger(id))) {
    throw new Error('Choose cards from your own collection.');
  }
  if (ids.length > FAVORITE_LIMIT || new Set(ids).size !== ids.length) {
    throw new Error('Choose up to five different cards.');
  }
  const ownedIds = new Set(inventoryRepo.findCollection(username).map((e) => e.card.id));
  if (!ids.every((id) => ownedIds.has(id))) {
    throw new Error('Choose cards from your own collection.');
  }
  user.favoriteCardIds = ids;
}

export function playSkirmish(playerTeam, opponentTeam) {
  const validate = (team) => {
    const distinctIds = new Set(team.map((p) => p.card.id));
    if (team.length !== SKIRMISH_TEAM_SIZE || team.some((p) => p.card.retired) || distinctIds.size !== SKIRMISH_TEAM_SIZE) {
      throw new Error('Choose three different active cards.');
    }
    const levelSum = team.reduce((sum, p) => sum + p.card.rank, 0);
    if (levelSum > SKIRMISH_BUDGET) {
      throw new Error(`Your team's total level cannot exceed ${SKIRMISH_BUDGET}.`);
    }
  };
  validate(playerTeam);
  validate(opponentTeam);

  const deltaNone = () => ({ attack: 0, defense: 0, opponentAttack: 0, opponentDefense: 0 });
  const deltaSummary = (d) => {
    const vals = [];
    if (d.attack !== 0) vals.push(`${d.attack > 0 ? '+' : ''}${d.attack} ATK`);
    if (d.defense !== 0) vals.push(`${d.defense > 0 ? '+' : ''}${d.defense} DEF`);
    if (d.opponentAttack !== 0) vals.push(`opponent −${d.opponentAttack} ATK`);
    if (d.opponentDefense !== 0) vals.push(`opponent −${d.opponentDefense} DEF`);
    return vals.join(', ');
  };
  const resolve = (self, foe, last, lastOutcome, events) => {
    const card = self.card;
    const s = card.effectStrength;
    const sameElement = last && last.card.elementFamilyKey === card.elementFamilyKey;
    let delta = deltaNone();
    switch (card.effect.name) {
      case 'OVERHEAT':
        if (self.stance.name === 'STRIKE') delta = { attack: s, defense: -200, opponentAttack: 0, opponentDefense: 0 };
        break;
      case 'PURSUIT':
        if (lastOutcome > 0) delta = { attack: s, defense: 0, opponentAttack: 0, opponentDefense: 0 };
        break;
      case 'WARD':
        if (self.stance.name === 'GUARD') delta = { attack: 0, defense: s, opponentAttack: 0, opponentDefense: 0 };
        break;
      case 'ROOT':
        if (sameElement) delta = { attack: 0, defense: s, opponentAttack: 0, opponentDefense: 0 };
        break;
      case 'KINSHIP':
        if (last && last.card.creatureType === card.creatureType) delta = { attack: 0, defense: s, opponentAttack: 0, opponentDefense: 0 };
        break;
      case 'CURSE':
        if (foe.card.rank >= card.rank) delta = { attack: 0, defense: 0, opponentAttack: s, opponentDefense: 0 };
        break;
      case 'EXPOSE':
        if (foe.stance.name === 'GUARD') delta = { attack: 0, defense: 0, opponentAttack: 0, opponentDefense: s };
        break;
      case 'UNDERTOW':
        if (foe.stance.name === 'STRIKE') delta = { attack: 0, defense: s, opponentAttack: 0, opponentDefense: 0 };
        break;
      case 'FLOW':
        if (foe.stance.name === 'STRIKE') delta = { attack: 0, defense: s, opponentAttack: 0, opponentDefense: 0 };
        else if (foe.stance.name === 'GUARD') delta = { attack: s, defense: 0, opponentAttack: 0, opponentDefense: 0 };
        break;
      case 'VENGEANCE':
        if (lastOutcome < 0) delta = { attack: s, defense: 0, opponentAttack: 0, opponentDefense: 0 };
        break;
      default:
        break;
    }
    const summary = deltaSummary(delta);
    if (summary) events.push(`${card.name} · ${summary}`);
    if (sameElement && lastOutcome < 0 && last.card.effect.name === 'RALLY') {
      const rally = last.card.effectStrength;
      events.push(`${last.card.name} rallies ${card.name} · +${rally} ATK`);
      return { ...delta, attack: delta.attack + rally };
    }
    return delta;
  };
  const effective = (pick, own, other) => ({
    attack: Math.max(0, pick.card.attack + pick.stance.attack + own.attack - other.opponentAttack),
    defense: Math.max(0, pick.card.defense + pick.stance.defense + own.defense - other.opponentDefense)
  });

  const rounds = [];
  for (let i = 0; i < SKIRMISH_TEAM_SIZE; i++) {
    const left = playerTeam[i];
    const right = opponentTeam[i];
    const prev = i === 0 ? null : rounds[rounds.length - 1];
    const outcome = prev ? prev.outcome : 0;
    const effects = [];
    const leftBuff = resolve(left, right, prev ? prev.player : null, outcome, effects);
    const rightBuff = resolve(right, left, prev ? prev.opponent : null, -outcome, effects);
    const playerStats = effective(left, leftBuff, rightBuff);
    const opponentStats = effective(right, rightBuff, leftBuff);
    const playerDamage = Math.max(0, playerStats.attack - opponentStats.defense);
    const opponentDamage = Math.max(0, opponentStats.attack - playerStats.defense);
    const roundOutcome = playerDamage > opponentDamage ? 1 : playerDamage < opponentDamage ? -1 : 0;
    rounds.push({
      player: left,
      opponent: right,
      playerStats,
      opponentStats,
      playerDamage,
      opponentDamage,
      effects,
      outcome: roundOutcome
    });
  }
  const playerWins = rounds.filter((r) => r.outcome > 0).length;
  const opponentWins = rounds.filter((r) => r.outcome < 0).length;
  const title = playerWins === opponentWins ? 'Draw' : playerWins > opponentWins ? 'You win' : 'Rival wins';
  return { rounds, playerWins, opponentWins, title };
}

export function getRivalTeam(rival) {
  const active = cardsRepo.findActiveByDesignIndexIn(rival.slots.map((s) => s.artIndex));
  const byArt = new Map(active.map((c) => [c.designIndex, c]));
  const team = [];
  for (const slot of rival.slots) {
    const card = byArt.get(slot.artIndex);
    if (card) team.push({ card, stance: STANCE_BY_NAME[slot.stance] });
  }
  return team;
}

export function generateArenaOpponent(preferredCoverName = null) {
  const cover = (preferredCoverName && PACK_COVER_BY_NAME[preferredCoverName])
    ? PACK_COVER_BY_NAME[preferredCoverName]
    : PACK_COVERS[crypto.randomInt(PACK_COVERS.length)];
  const active = cardsRepo.findActive();
  const weighted = active
    .map((card) => ({ card, weight: coverWeight(cover, card) }))
    .filter((item) => item.weight > 0);
  const pool = weighted.length >= ARENA_TEAM_SIZE
    ? weighted
    : active.map((card) => ({ card, weight: 1 }));

  const chosen = [];
  const remaining = [...pool];
  while (chosen.length < ARENA_TEAM_SIZE && remaining.length > 0) {
    const totalWeight = remaining.reduce((sum, item) => sum + item.weight, 0);
    let roll = crypto.randomInt(totalWeight);
    let pickIdx = remaining.length - 1;
    for (let i = 0; i < remaining.length; i++) {
      roll -= remaining[i].weight;
      if (roll < 0) {
        pickIdx = i;
        break;
      }
    }
    const [picked] = remaining.splice(pickIdx, 1);
    const aiStance = crypto.randomInt(2) === 0 ? 'ATK' : 'DEF';
    chosen.push({ cardId: picked.card.id, stance: aiStance });
  }
  return { coverName: cover.name, coverLabel: cover.label, coverFileName: cover.fileName, slots: chosen };
}

export function hydrateArenaOpponent(opponentSpec) {
  if (!opponentSpec || !Array.isArray(opponentSpec.slots)) return null;
  const slots = opponentSpec.slots
    .map((slot) => {
      const card = cardsRepo.findActiveById(slot.cardId);
      if (!card) return null;
      return { card, stance: slot.stance === 'DEF' ? 'DEF' : 'ATK' };
    })
    .filter(Boolean);
  if (slots.length !== ARENA_TEAM_SIZE) return null;
  return {
    coverName: opponentSpec.coverName,
    coverLabel: opponentSpec.coverLabel,
    coverFileName: opponentSpec.coverFileName,
    slots
  };
}

export function playArena(username, cardIds, stances, opponentSpec) {
  const user = usersRepo.findByUsername(username);
  if (!user) {
    const err = new Error('Account not found.');
    err.status = 404;
    throw err;
  }
  const status = getArenaStatus(user);
  if (status.remaining <= 0) {
    const err = new Error(`Daily Arena limit reached (${ARENA_DAILY_LIMIT}/${ARENA_DAILY_LIMIT}). Resets at 00:00 UTC.`);
    err.status = 429;
    throw err;
  }

  if (!Array.isArray(cardIds) || !Array.isArray(stances)
      || cardIds.length !== ARENA_TEAM_SIZE || stances.length !== ARENA_TEAM_SIZE) {
    const err = new Error('Choose 3 unique cards and a stance for each round.');
    err.status = 400;
    throw err;
  }
  const uniqueIds = new Set(cardIds);
  if (uniqueIds.size !== ARENA_TEAM_SIZE || cardIds.some((id) => !Number.isInteger(id))) {
    const err = new Error('Each round must use a different card from your collection.');
    err.status = 400;
    throw err;
  }
  const validStances = stances.map((s) => String(s || '').toUpperCase());
  if (validStances.some((s) => s !== 'ATK' && s !== 'DEF')) {
    const err = new Error('Choose ATK or DEF for every round.');
    err.status = 400;
    throw err;
  }

  const owned = inventoryRepo.findCollection(username)
    .map((e) => e.card)
    .filter((c) => !c.retired);
  const ownedById = new Map(owned.map((c) => [c.id, c]));
  const playerCards = cardIds.map((id) => ownedById.get(id));
  if (playerCards.some((c) => !c)) {
    const err = new Error('Choose active cards from your own collection.');
    err.status = 400;
    throw err;
  }

  const opponent = hydrateArenaOpponent(opponentSpec);
  if (!opponent) {
    const err = new Error('Opponent lineup expired. Please start a fresh Arena match.');
    err.status = 400;
    throw err;
  }

  const rounds = [];
  for (let i = 0; i < ARENA_TEAM_SIZE; i++) {
    const pCard = playerCards[i];
    const pStance = validStances[i];
    const oSlot = opponent.slots[i];
    const oCard = oSlot.card;
    const oStance = pStance === 'ATK' ? 'DEF' : 'ATK';
    const playerValue = pStance === 'ATK' ? pCard.attack : pCard.defense;
    const opponentValue = pStance === 'ATK' ? oCard.defense : oCard.attack;
    const outcome = playerValue > opponentValue ? 1 : playerValue < opponentValue ? -1 : 0;
    rounds.push({
      roundNumber: i + 1,
      player: { card: pCard, stance: pStance, value: playerValue },
      opponent: { card: oCard, stance: oStance, value: opponentValue },
      outcome,
      winnerLabel: outcome > 0 ? 'You win' : outcome < 0 ? 'AI wins' : 'Draw'
    });
  }

  const playerWins = rounds.filter((r) => r.outcome > 0).length;
  const opponentWins = rounds.filter((r) => r.outcome < 0).length;
  const draws = rounds.filter((r) => r.outcome === 0).length;
  let matchOutcome;
  let matchTitle;
  let coinsEarned;
  if (playerWins > opponentWins) {
    matchOutcome = 'win';
    matchTitle = 'Victory!';
    coinsEarned = ARENA_REWARDS.win;
  } else if (playerWins < opponentWins) {
    matchOutcome = 'loss';
    matchTitle = 'Defeat';
    coinsEarned = ARENA_REWARDS.loss;
  } else {
    matchOutcome = 'draw';
    matchTitle = 'Draw';
    coinsEarned = ARENA_REWARDS.draw;
  }

  user.dailyBattlesUsed = (user.dailyBattlesUsed || 0) + 1;
  user.lastBattleResetAt = utcDateString();
  if (user.coins <= INT_MAX - coinsEarned) {
    user.coins += coinsEarned;
  }

  return {
    opponent,
    rounds,
    playerWins,
    opponentWins,
    draws,
    matchOutcome,
    matchTitle,
    coinsEarned,
    newBalance: user.coins,
    status: getArenaStatus(user)
  };
}

export function getForgeSummary(username) {
  const user = usersRepo.findByUsername(username);
  if (!user) return { duplicates: [], totalExtraCopies: 0, totalExtraCoins: 0, salvageValues: SALVAGE_VALUES };
  const duplicates = inventoryRepo.findDuplicatesByAccount(user.id)
    .map(({ uc, card }) => {
      const extraCopies = uc.quantity - 1;
      const unitValue = getSalvageValue(card);
      return {
        card,
        quantity: uc.quantity,
        extraCopies,
        unitValue,
        totalValue: extraCopies * unitValue
      };
    })
    .sort((a, b) => b.unitValue - a.unitValue || a.card.artIndex - b.card.artIndex || a.card.name.localeCompare(b.card.name));
  const totalExtraCopies = duplicates.reduce((sum, d) => sum + d.extraCopies, 0);
  const totalExtraCoins = duplicates.reduce((sum, d) => sum + d.totalValue, 0);
  return { duplicates, totalExtraCopies, totalExtraCoins, salvageValues: SALVAGE_VALUES };
}

export function salvageDuplicate(username, cardId) {
  const user = usersRepo.findByUsername(username);
  if (!user) {
    const err = new Error('Account not found.');
    err.status = 404;
    throw err;
  }
  const id = Number(cardId);
  if (!Number.isInteger(id)) {
    const err = new Error('Invalid card.');
    err.status = 400;
    throw err;
  }
  const entry = inventoryRepo.findEntry(user.id, id);
  if (!entry) {
    const err = new Error('You do not own this card.');
    err.status = 400;
    throw err;
  }
  if (entry.quantity <= 1) {
    const err = new Error('You must keep at least 1 copy of each card in your collection.');
    err.status = 400;
    throw err;
  }
  const rawCard = cardsRepo.findById(id);
  const unitValue = rawCard ? getSalvageValue(rawCard) : 10;
  if (user.coins > INT_MAX - unitValue) {
    const err = new Error('Your wallet cannot hold more coins.');
    err.status = 400;
    throw err;
  }
  entry.quantity -= 1;
  user.coins += unitValue;
  return {
    cardName: rawCard ? rawCard.name : 'Card',
    coinsEarned: unitValue,
    remainingQuantity: entry.quantity,
    newBalance: user.coins
  };
}

export function salvageAllDuplicates(username) {
  const user = usersRepo.findByUsername(username);
  if (!user) {
    const err = new Error('Account not found.');
    err.status = 404;
    throw err;
  }
  const dupes = inventoryRepo.findDuplicatesByAccount(user.id);
  if (dupes.length === 0) {
    const err = new Error('No duplicate cards available to salvage.');
    err.status = 400;
    throw err;
  }
  let totalCopies = 0;
  let totalCoins = 0;
  for (const { uc, card } of dupes) {
    const extras = uc.quantity - 1;
    if (extras <= 0) continue;
    totalCopies += extras;
    totalCoins += extras * getSalvageValue(card);
  }
  if (user.coins > INT_MAX - totalCoins) {
    const err = new Error('Your wallet cannot hold more coins.');
    err.status = 400;
    throw err;
  }
  for (const { uc } of dupes) {
    if (uc.quantity > 1) uc.quantity = 1;
  }
  user.coins += totalCoins;
  return {
    totalCopies,
    totalCoins,
    uniqueCardsSalvaged: dupes.length,
    newBalance: user.coins
  };
}
