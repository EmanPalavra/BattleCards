import bcrypt from 'bcryptjs';
import {
  PACK_COVERS,
  enrichCard,
  enrichPack,
  loadSeedCardRows
} from './domain.js';

const BOOSTER_DESCRIPTION = 'Five cards from First Edition.';

const state = {
  seq: {
    user: 1,
    card: 1,
    pack: 1,
    opening: 1
  },
  users: [],
  cards: [],
  packs: [],
  userCards: [], // { accountId, cardId, quantity }
  openings: [],  // { id, accountId, packName, drawnCards, price, openedAt, requestKey, items: [{ slot, cardName, rarity }] }
  rememberTokens: new Map() // token -> { username, expiresAt }
};

function createUserRecord(username, passwordHash, role) {
  return {
    id: state.seq.user++,
    username: username.toLowerCase(),
    passwordHash,
    role,
    coins: 500,
    avatar: null, // Buffer | null
    avatarMime: 'image/jpeg',
    milestoneFlags: 0,
    favoriteCardIds: [],
    lastDailyClaimAt: null,
    dailyBattlesUsed: 0,
    lastBattleResetAt: null
  };
}

function createBooster(cover, price) {
  const description = cover.ordinal < 4
    ? BOOSTER_DESCRIPTION
    : `${cover.theme}. Five cards, with one premium slot.`;
  return {
    id: state.seq.pack++,
    name: cover.label,
    description,
    price,
    cardCount: 5,
    cover: cover.name,
    retired: false
  };
}

export function initStore() {
  if (state.cards.length > 0 || state.users.length > 0) return;

  const demoEnabled = (process.env.DEMO_ENABLED ?? 'true').toLowerCase() !== 'false';
  if (!demoEnabled) return;

  const adminPassword = process.env.ADMIN_PASSWORD || 'BattleCards2027!';
  state.users.push(createUserRecord('admin', bcrypt.hashSync(adminPassword, 10), 'ADMIN'));

  for (const row of loadSeedCardRows()) {
    state.cards.push({
      id: state.seq.card++,
      ...row
    });
  }

  const initialPacks = [
    ['EMBER', 90],
    ['TIDE', 120],
    ['HOLLOW', 150],
    ['IRONWOOD', 180],
    ['WRATH', 150],
    ['ASTRAL', 150],
    ['THRONE', 150]
  ];
  for (const [coverName, price] of initialPacks) {
    const cover = PACK_COVERS.find((c) => c.name === coverName);
    state.packs.push(createBooster(cover, price));
  }
}

export function decorateUser(user) {
  if (!user) return null;
  return {
    id: user.id,
    username: user.username,
    role: user.role,
    coins: user.coins,
    hasAvatar: () => user.avatar !== null,
    avatar: user.avatar,
    avatarMime: user.avatarMime || 'image/jpeg',
    milestoneFlags: user.milestoneFlags,
    favoriteCardIds: [...user.favoriteCardIds],
    lastDailyClaimAt: user.lastDailyClaimAt,
    dailyBattlesUsed: user.dailyBattlesUsed || 0,
    lastBattleResetAt: user.lastBattleResetAt,
    hasMilestone: (milestone) => (user.milestoneFlags & milestone.flag) !== 0
  };
}

export const usersRepo = {
  findByUsername(username) {
    const key = String(username || '').toLowerCase();
    return state.users.find((u) => u.username === key) || null;
  },
  existsByUsername(username) {
    return this.findByUsername(username) !== null;
  },
  create(username, passwordHash, role = 'USER') {
    const user = createUserRecord(username, passwordHash, role);
    state.users.push(user);
    return user;
  }
};

export const cardsRepo = {
  findAll({ includeRetired = true } = {}) {
    return state.cards
      .filter((c) => includeRetired || !c.retired)
      .map(enrichCard);
  },
  findActive() {
    return this.findAll({ includeRetired: false });
  },
  findActiveOrOwned(username) {
    const ownedIds = new Set(inventoryRepo.findCollection(username).map((e) => e.card.id));
    return state.cards
      .filter((c) => !c.retired || ownedIds.has(c.id))
      .map(enrichCard);
  },
  findById(id) {
    const card = state.cards.find((c) => c.id === Number(id));
    return card || null;
  },
  findActiveById(id) {
    const card = this.findById(id);
    if (!card || card.retired) return null;
    return enrichCard(card);
  },
  findActiveByDesignIndexIn(indices) {
    const set = new Set(indices);
    return state.cards
      .filter((c) => !c.retired && c.designIndex != null && set.has(c.designIndex))
      .map(enrichCard);
  },
  create(data) {
    const card = {
      id: state.seq.card++,
      name: data.name,
      element: data.element,
      rarity: data.rarity,
      attack: data.attack,
      defense: data.defense,
      description: data.description,
      artIndex: data.artIndex,
      designIndex: null,
      retired: false
    };
    state.cards.push(card);
    return enrichCard(card);
  },
  update(id, data) {
    const card = this.findById(id);
    if (!card) return null;
    card.name = data.name;
    card.element = data.element;
    card.rarity = data.rarity;
    card.attack = data.attack;
    card.defense = data.defense;
    card.description = data.description;
    card.artIndex = data.artIndex;
    return enrichCard(card);
  },
  delete(id) {
    const idx = state.cards.findIndex((c) => c.id === Number(id));
    if (idx === -1) return false;
    state.cards.splice(idx, 1);
    return true;
  }
};

export const packsRepo = {
  findAll() {
    return state.packs.map(enrichPack);
  },
  findActive() {
    return state.packs.filter((p) => !p.retired).map(enrichPack);
  },
  findById(id) {
    const pack = state.packs.find((p) => p.id === Number(id));
    return pack || null;
  },
  create(data) {
    const pack = {
      id: state.seq.pack++,
      name: data.name,
      description: data.description,
      price: data.price,
      cardCount: data.cardCount,
      cover: data.cover,
      retired: false
    };
    state.packs.push(pack);
    return enrichPack(pack);
  },
  update(id, data) {
    const pack = this.findById(id);
    if (!pack) return null;
    pack.name = data.name;
    pack.description = data.description;
    pack.price = data.price;
    pack.cardCount = data.cardCount;
    pack.cover = data.cover;
    return enrichPack(pack);
  },
  delete(id) {
    const idx = state.packs.findIndex((p) => p.id === Number(id));
    if (idx === -1) return false;
    state.packs.splice(idx, 1);
    return true;
  }
};

export const inventoryRepo = {
  findCollection(username) {
    const user = usersRepo.findByUsername(username);
    if (!user) return [];
    const results = [];
    for (const uc of state.userCards) {
      if (uc.accountId !== user.id) continue;
      const rawCard = cardsRepo.findById(uc.cardId);
      if (!rawCard) continue;
      results.push({ card: enrichCard(rawCard), quantity: uc.quantity });
    }
    results.sort((a, b) => a.card.artIndex - b.card.artIndex || a.card.name.localeCompare(b.card.name));
    return results;
  },
  existsByCardId(cardId) {
    return state.userCards.some((uc) => uc.cardId === Number(cardId));
  },
  findQuantities(username, cardIds) {
    const user = usersRepo.findByUsername(username);
    const map = new Map();
    if (!user) return map;
    const allowed = new Set(cardIds.map(Number));
    for (const uc of state.userCards) {
      if (uc.accountId === user.id && allowed.has(uc.cardId)) {
        map.set(uc.cardId, uc.quantity);
      }
    }
    return map;
  },
  addCard(accountId, cardId) {
    let uc = state.userCards.find((x) => x.accountId === accountId && x.cardId === cardId);
    if (!uc) {
      uc = { accountId, cardId, quantity: 1 };
      state.userCards.push(uc);
      return { isNew: true, quantity: 1 };
    }
    uc.quantity += 1;
    return { isNew: false, quantity: uc.quantity };
  },
  countActiveOwned(username) {
    return this.findCollection(username).filter((e) => !e.card.retired).length;
  },
  totalCopies(username) {
    return this.findCollection(username).reduce((sum, e) => sum + e.quantity, 0);
  },
  findEntry(accountId, cardId) {
    return state.userCards.find((x) => x.accountId === accountId && x.cardId === Number(cardId)) || null;
  },
  findDuplicatesByAccount(accountId) {
    const results = [];
    for (const uc of state.userCards) {
      if (uc.accountId !== accountId || uc.quantity <= 1) continue;
      const rawCard = cardsRepo.findById(uc.cardId);
      if (!rawCard) continue;
      results.push({ uc, card: enrichCard(rawCard) });
    }
    return results;
  }
};

export const historyRepo = {
  existsByAccountIdAndRequestKey(accountId, requestKey) {
    return state.openings.some((o) => o.accountId === accountId && o.requestKey === requestKey);
  },
  save(accountId, packName, drawnCards, price, requestKey) {
    const opening = {
      id: state.seq.opening++,
      accountId,
      packName,
      drawnCards: drawnCards.map((c) => `${c.name} (${c.rarity.label})`).join(', '),
      price,
      openedAt: new Date().toISOString(),
      requestKey,
      items: drawnCards.map((card, index) => ({
        slot: index + 1,
        cardName: card.name,
        rarity: card.rarity
      }))
    };
    state.openings.push(opening);
    return opening;
  },
  findByAccountId(accountId) {
    return state.openings
      .filter((o) => o.accountId === accountId)
      .slice()
      .reverse();
  }
};

export const rememberRepo = {
  save(token, username) {
    const expiresAt = Date.now() + 30 * 24 * 60 * 60 * 1000;
    state.rememberTokens.set(token, { username, expiresAt });
  },
  find(token) {
    const entry = state.rememberTokens.get(token);
    if (!entry) return null;
    if (Date.now() > entry.expiresAt) {
      state.rememberTokens.delete(token);
      return null;
    }
    return entry.username;
  },
  delete(token) {
    state.rememberTokens.delete(token);
  }
};
