import crypto from 'node:crypto';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import express from 'express';
import session from 'express-session';
import methodOverride from 'method-override';
import bcrypt from 'bcryptjs';

import {
  LAST_ART_INDEX,
  PACK_COVERS,
  PACK_COVER_BY_NAME,
  RARITIES,
  RARITY_BY_NAME,
  RIVALS,
  RIVAL_BY_NAME,
  STANCES,
  STANCE_BY_NAME,
  enrichCard,
  enrichPack
} from './lib/domain.js';
import {
  cardsRepo,
  decorateUser,
  historyRepo,
  initStore,
  inventoryRepo,
  packsRepo,
  rememberRepo,
  usersRepo
} from './lib/store.js';
import {
  ARENA_DAILY_LIMIT,
  ARENA_REWARDS,
  ARENA_TEAM_SIZE,
  FAVORITE_LIMIT,
  SKIRMISH_BUDGET,
  SKIRMISH_TEAM_SIZE,
  claimDailyCoins,
  filterCards,
  generateArenaOpponent,
  getAlbum,
  getArenaStatus,
  getCatalogue,
  getComparison,
  getDailyClaimStatus,
  getForgeSummary,
  getOverview,
  getRivalTeam,
  getSalvageValue,
  getShop,
  getShowcase,
  hydrateArenaOpponent,
  openPack,
  paginate,
  playArena,
  playSkirmish,
  salvageAllDuplicates,
  salvageDuplicate,
  saveFavorites
} from './lib/services.js';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const PORT = Number(process.env.PORT) || 3000;
const HOST = '0.0.0.0';
const MAX_UPLOAD_BYTES = 5 * 1024 * 1024;
const REMEMBER_COOKIE = 'bc_remember';
const REMEMBER_MAX_AGE = 30 * 24 * 60 * 60 * 1000;

initStore();

const app = express();
app.set('trust proxy', 1);
app.set('view engine', 'ejs');
app.set('views', path.join(__dirname, 'views'));

app.use(express.static(path.join(__dirname, 'public')));
app.use(express.urlencoded({ extended: true }));
app.use(methodOverride((req) => {
  if (req.body && typeof req.body === 'object' && '_method' in req.body) {
    const method = String(req.body._method).toUpperCase();
    delete req.body._method;
    return method;
  }
  return undefined;
}));

const sessionSecret = process.env.SESSION_SECRET || crypto.randomBytes(32).toString('hex');
app.use(session({
  name: 'bc.sid',
  secret: sessionSecret,
  resave: false,
  saveUninitialized: false,
  cookie: {
    httpOnly: true,
    sameSite: 'lax',
    maxAge: 7 * 24 * 60 * 60 * 1000
  }
}));

function parseCookies(header) {
  const cookies = {};
  if (!header) return cookies;
  for (const part of header.split(';')) {
    const idx = part.indexOf('=');
    if (idx === -1) continue;
    const key = part.slice(0, idx).trim();
    const val = part.slice(idx + 1).trim();
    cookies[key] = decodeURIComponent(val);
  }
  return cookies;
}

function isSecureRequest(req) {
  return req.secure || req.headers['x-forwarded-proto'] === 'https';
}

function setCookie(res, req, name, value, maxAge) {
  const secure = isSecureRequest(req);
  const parts = [
    `${name}=${encodeURIComponent(value)}`,
    'Path=/',
    'HttpOnly',
    `SameSite=${secure ? 'None' : 'Lax'}`
  ];
  if (secure) parts.push('Secure');
  if (typeof maxAge === 'number') parts.push(`Max-Age=${Math.floor(maxAge / 1000)}`);
  res.append('Set-Cookie', parts.join('; '));
}

function clearCookie(res, req, name) {
  setCookie(res, req, name, '', 0);
}

// Adjust session cookie attributes dynamically when running behind HTTPS iframe proxy.
app.use((req, _res, next) => {
  if (isSecureRequest(req)) {
    req.session.cookie.secure = true;
    req.session.cookie.sameSite = 'none';
  }
  next();
});

// Restore remembered user & bind common view locals + flash messages.
app.use((req, _res, next) => {
  if (!req.session.username) {
    const cookies = parseCookies(req.headers.cookie);
    const token = cookies[REMEMBER_COOKIE];
    if (token) {
      const remembered = rememberRepo.find(token);
      if (remembered && usersRepo.findByUsername(remembered)) {
        req.session.username = remembered;
      }
    }
  }
  if (!req.session.csrfToken) {
    req.session.csrfToken = crypto.randomBytes(24).toString('hex');
  }
  next();
});

app.use((req, res, next) => {
  const rawUser = req.session.username ? usersRepo.findByUsername(req.session.username) : null;
  req.currentUser = rawUser;
  res.locals.currentUser = decorateUser(rawUser);
  res.locals.rarities = RARITIES;
  res.locals.csrfHeader = 'x-csrf-token';
  res.locals.csrfToken = req.session.csrfToken;
  res.locals.page = '';

  const flash = req.session.flash || {};
  delete req.session.flash;
  res.locals.message = flash.message || null;
  res.locals.error = flash.error || null;
  res.locals.coinsClaimed = Boolean(flash.coinsClaimed);
  res.locals.favoritesSaved = Boolean(flash.favoritesSaved);
  res.locals.openedPack = flash.openedPack || null;
  res.locals.opening = flash.opening || null;

  next();
});

function setFlash(req, data) {
  req.session.flash = { ...(req.session.flash || {}), ...data };
}

function requireAuth(req, res, next) {
  if (!req.currentUser) {
    return res.redirect('/login');
  }
  next();
}

function verifyCsrf(req, res, next) {
  const provided = req.headers['x-csrf-token'] || (req.body && req.body._csrf);
  if (!provided || provided !== req.session.csrfToken) {
    if (req.accepts(['html', 'json']) === 'json') {
      return res.status(403).json({ error: 'Invalid CSRF token. Refresh the page and try again.' });
    }
    return res.status(403).render('error', {
      status: 403,
      errorMessage: 'Invalid or expired form token. Please reload the page and try again.'
    });
  }
  next();
}

function requireAdmin(req, res, next) {
  if (!req.currentUser) {
    return res.redirect('/login');
  }
  if (req.currentUser.role !== 'ADMIN') {
    return res.status(403).render('error', {
      status: 403,
      errorMessage: 'You do not have permission to access this page.'
    });
  }
  next();
}

// --- Auth Routes ---

app.get('/login', (req, res) => {
  if (req.currentUser) return res.redirect('/');
  const loginCard = cardsRepo.findActiveByDesignIndexIn([35])[0] || null;
  res.render('login', {
    loginCard,
    paramError: 'error' in req.query,
    paramLogout: 'logout' in req.query,
    paramRegistered: 'registered' in req.query
  });
});

app.post('/login', (req, res) => {
  const username = String(req.body.username || '').trim().toLowerCase();
  const password = String(req.body.password || '');
  const rememberMe = req.body['remember-me'] === 'true' || req.body['remember-me'] === 'on';

  const user = usersRepo.findByUsername(username);
  if (!user || !bcrypt.compareSync(password, user.passwordHash)) {
    return res.redirect('/login?error');
  }
  req.session.regenerate((err) => {
    if (err) return res.redirect('/login?error');
    req.session.username = user.username;
    req.session.csrfToken = crypto.randomBytes(24).toString('hex');
    if (rememberMe) {
      const token = crypto.randomBytes(32).toString('hex');
      rememberRepo.save(token, user.username);
      setCookie(res, req, REMEMBER_COOKIE, token, REMEMBER_MAX_AGE);
    }
    res.redirect('/');
  });
});

app.get('/register', (req, res) => {
  if (req.currentUser) return res.redirect('/');
  res.render('register', {
    form: { username: '' },
    fieldErrors: {}
  });
});

app.post('/register', (req, res) => {
  const rawUsername = String(req.body.username || '').trim();
  const password = String(req.body.password || '');
  const fieldErrors = {};

  if (rawUsername.length < 3 || rawUsername.length > 30 || !/^[A-Za-z0-9_.-]+$/.test(rawUsername)) {
    fieldErrors.username = 'Username must be 3–30 characters (letters, numbers, _, ., -).';
  }
  if (password.length < 8) {
    fieldErrors.password = 'Password must be at least 8 characters.';
  } else if (Buffer.byteLength(password, 'utf8') > 72) {
    fieldErrors.password = 'Password is too long (max 72 bytes).';
  }

  const username = rawUsername.toLowerCase();
  if (!fieldErrors.username && usersRepo.existsByUsername(username)) {
    fieldErrors.username = 'Username already exists.';
  }

  if (Object.keys(fieldErrors).length > 0) {
    return res.status(400).render('register', {
      form: { username: rawUsername },
      fieldErrors
    });
  }

  usersRepo.create(username, bcrypt.hashSync(password, 10), 'USER');
  res.redirect('/login?registered');
});

app.post('/logout', (req, res) => {
  const cookies = parseCookies(req.headers.cookie);
  if (cookies[REMEMBER_COOKIE]) {
    rememberRepo.delete(cookies[REMEMBER_COOKIE]);
    clearCookie(res, req, REMEMBER_COOKIE);
  }
  req.session.destroy(() => {
    res.redirect('/login?logout');
  });
});

// --- Player Routes ---

app.get('/', requireAuth, (req, res) => {
  const data = getOverview(req.currentUser.username);
  res.render('dashboard', { ...data, page: 'home' });
});

app.get('/cards', requireAuth, (req, res) => {
  const q = String(req.query.q || '').slice(0, 80);
  const rarity = String(req.query.rarity || '').slice(0, 20);
  const element = String(req.query.element || '').slice(0, 30);
  const p = Number.parseInt(String(req.query.p || '0'), 10) || 0;
  const data = getCatalogue(req.currentUser.username, q, rarity, element, p);
  res.render('catalog', {
    cards: data.cardPage.content,
    cardPage: data.cardPage,
    owned: data.owned,
    q: data.q,
    selectedRarity: data.selectedRarity,
    selectedElement: data.selectedElement,
    elements: data.elements,
    page: 'cards'
  });
});

app.get('/cards/compare', requireAuth, (req, res) => {
  const attackerId = req.query.attacker ? Number(req.query.attacker) : null;
  const defenderId = req.query.defender ? Number(req.query.defender) : null;
  const data = getComparison(attackerId, defenderId);
  res.render('compare', {
    cards: data.cards,
    attackerId,
    defenderId,
    attacker: data.attacker,
    defender: data.defender,
    difference: data.difference,
    result: data.result,
    error: data.error,
    page: 'cards'
  });
});

app.get('/collection', requireAuth, (req, res) => {
  const data = getAlbum(res.locals.currentUser);
  const forge = getForgeSummary(req.currentUser.username);
  res.render('collection', {
    entries: data.entries,
    album: data.album,
    milestones: data.milestones,
    forge,
    getSalvageValue,
    page: 'collection'
  });
});

app.get('/forge', requireAuth, (req, res) => {
  const forge = getForgeSummary(req.currentUser.username);
  res.render('forge', {
    forge,
    page: 'forge'
  });
});

app.post('/collection/salvage/:cardId', requireAuth, verifyCsrf, (req, res) => {
  const returnTo = req.body.returnTo === 'forge' ? '/forge' : '/collection';
  try {
    const result = salvageDuplicate(req.currentUser.username, req.params.cardId);
    setFlash(req, {
      message: `Salvaged 1 duplicate ${result.cardName} for +${result.coinsEarned} coins (${result.remainingQuantity} left).`
    });
  } catch (err) {
    setFlash(req, { error: err.message });
    if (err.status === 400 && req.headers.accept && req.headers.accept.includes('application/json')) {
      return res.status(400).json({ error: err.message });
    }
  }
  res.redirect(returnTo);
});

app.post('/collection/salvage-all', requireAuth, verifyCsrf, (req, res) => {
  const returnTo = req.body.returnTo === 'forge' ? '/forge' : '/collection';
  try {
    const result = salvageAllDuplicates(req.currentUser.username);
    setFlash(req, {
      message: `Salvaged ${result.totalCopies} extra ${result.totalCopies === 1 ? 'copy' : 'copies'} across ${result.uniqueCardsSalvaged} ${result.uniqueCardsSalvaged === 1 ? 'card' : 'cards'} for +${result.totalCoins} coins!`
    });
  } catch (err) {
    setFlash(req, { error: err.message });
  }
  res.redirect(returnTo);
});

app.get('/packs', requireAuth, (req, res) => {
  const data = getShop();
  res.render('packs', {
    ...data,
    dailyClaim: getDailyClaimStatus(req.currentUser),
    page: 'packs'
  });
});

app.post('/packs/daily-coins', requireAuth, verifyCsrf, (req, res) => {
  try {
    claimDailyCoins(req.currentUser.username);
    setFlash(req, {
      message: '250 coins added to your wallet.',
      coinsClaimed: true
    });
    return res.redirect('/packs');
  } catch (err) {
    const status = err.status || 400;
    const data = getShop();
    res.locals.currentUser = decorateUser(req.currentUser);
    res.locals.error = err.message;
    res.locals.message = null;
    res.locals.coinsClaimed = false;
    return res.status(status).render('packs', {
      ...data,
      dailyClaim: getDailyClaimStatus(req.currentUser),
      page: 'packs'
    });
  }
});

// --- Quick Arena (3v3 PvE) Routes ---

function ensureArenaOpponent(req, preferredTheme = null, forceNew = false) {
  if (forceNew || !req.session.arenaOpponent || preferredTheme) {
    req.session.arenaOpponent = generateArenaOpponent(preferredTheme);
  }
  let hydrated = hydrateArenaOpponent(req.session.arenaOpponent);
  if (!hydrated) {
    req.session.arenaOpponent = generateArenaOpponent(null);
    hydrated = hydrateArenaOpponent(req.session.arenaOpponent);
  }
  return hydrated;
}

function nextBattleToken(req) {
  const token = crypto.randomBytes(16).toString('hex');
  req.session.arenaBattleToken = token;
  return token;
}

app.get('/arena', requireAuth, (req, res) => {
  const owned = inventoryRepo.findCollection(req.currentUser.username)
    .map((e) => e.card)
    .filter((c) => !c.retired);
  const theme = req.query.theme ? String(req.query.theme).toUpperCase() : null;
  const reroll = req.query.reroll === '1';
  const opponent = ensureArenaOpponent(req, theme, reroll);
  const status = getArenaStatus(req.currentUser);
  const battleToken = nextBattleToken(req);
  res.render('arena', {
    page: 'arena',
    owned,
    opponent,
    covers: PACK_COVERS,
    selectedTheme: opponent.coverName,
    status,
    teamSize: ARENA_TEAM_SIZE,
    dailyLimit: ARENA_DAILY_LIMIT,
    rewards: ARENA_REWARDS,
    battleToken,
    chosenCards: [],
    chosenStances: ['ATK', 'ATK', 'ATK'],
    matchResult: null
  });
});

app.post('/arena', requireAuth, verifyCsrf, (req, res) => {
  const owned = inventoryRepo.findCollection(req.currentUser.username)
    .map((e) => e.card)
    .filter((c) => !c.retired);
  const rawCardIds = Array.isArray(req.body.cardIds) ? req.body.cardIds : (req.body.cardIds ? [req.body.cardIds] : []);
  const rawStances = Array.isArray(req.body.stances) ? req.body.stances : (req.body.stances ? [req.body.stances] : []);
  const chosenCards = rawCardIds.map((v) => Number.parseInt(String(v), 10));
  const chosenStances = rawStances.map((v) => String(v || 'ATK').toUpperCase());
  const submittedToken = String(req.body.battleToken || '');
  const expectedToken = req.session.arenaBattleToken;

  const renderArenaError = (httpStatus, errMessage) => {
    const opponent = ensureArenaOpponent(req);
    const status = getArenaStatus(req.currentUser);
    res.locals.currentUser = decorateUser(req.currentUser);
    res.locals.error = errMessage;
    return res.status(httpStatus).render('arena', {
      page: 'arena',
      owned,
      opponent,
      covers: PACK_COVERS,
      selectedTheme: opponent.coverName,
      status,
      teamSize: ARENA_TEAM_SIZE,
      dailyLimit: ARENA_DAILY_LIMIT,
      rewards: ARENA_REWARDS,
      battleToken: nextBattleToken(req),
      chosenCards,
      chosenStances,
      matchResult: null
    });
  };

  if (!expectedToken || !submittedToken || submittedToken !== expectedToken) {
    return renderArenaError(409, 'This battle was already submitted or expired. Start a new match.');
  }
  delete req.session.arenaBattleToken;

  try {
    const matchResult = playArena(req.currentUser.username, chosenCards, chosenStances, req.session.arenaOpponent);
    const nextOpponent = ensureArenaOpponent(req, null, true);
    res.locals.currentUser = decorateUser(req.currentUser);
    return res.render('arena', {
      page: 'arena',
      owned,
      opponent: nextOpponent,
      covers: PACK_COVERS,
      selectedTheme: nextOpponent.coverName,
      status: matchResult.status,
      teamSize: ARENA_TEAM_SIZE,
      dailyLimit: ARENA_DAILY_LIMIT,
      rewards: ARENA_REWARDS,
      battleToken: nextBattleToken(req),
      chosenCards,
      chosenStances,
      matchResult
    });
  } catch (err) {
    return renderArenaError(err.status || 400, err.message);
  }
});

app.post('/packs/:id/open', requireAuth, (req, res) => {
  const packId = Number(req.params.id);
  const purchaseKey = String(req.body.purchaseKey || '').trim();
  try {
    const result = openPack(req.currentUser.username, packId, purchaseKey);
    setFlash(req, {
      opening: result.opening,
      openedPack: result.pack
    });
  } catch (err) {
    setFlash(req, { error: err.message });
  }
  res.redirect('/packs');
});

app.get('/history', requireAuth, (req, res) => {
  const p = Number.parseInt(String(req.query.p || '0'), 10) || 0;
  const all = historyRepo.findByAccountId(req.currentUser.id);
  const historyPage = paginate(all, p, 20);
  res.render('history', {
    openings: historyPage.content,
    historyPage,
    page: 'history'
  });
});

// --- Profile Routes ---

app.get('/profile', requireAuth, (req, res) => {
  const showcase = getShowcase(req.currentUser.username);
  res.render('profile', {
    page: 'profile',
    showcase,
    favoriteLimit: FAVORITE_LIMIT,
    avatarSaved: req.query.avatar != null
  });
});

app.post('/profile/favorites', requireAuth, (req, res) => {
  let rawIds = req.body.cardIds;
  if (rawIds == null) rawIds = [];
  else if (!Array.isArray(rawIds)) rawIds = [rawIds];
  try {
    saveFavorites(req.currentUser.username, rawIds);
    setFlash(req, {
      message: 'Favorite cards saved.',
      favoritesSaved: true
    });
  } catch (err) {
    setFlash(req, { error: err.message });
  }
  res.redirect('/profile');
});

app.get('/profile/avatar', requireAuth, (req, res) => {
  if (!req.currentUser.avatar) {
    res.set('Cache-Control', 'no-store');
    return res.status(404).end();
  }
  res.set('Cache-Control', 'no-store');
  res.type(req.currentUser.avatarMime || 'image/jpeg');
  res.send(req.currentUser.avatar);
});

app.post('/profile/avatar', requireAuth, (req, res) => {
  const token = req.headers['x-csrf-token'];
  if (!token || token !== req.session.csrfToken) {
    return res.status(403).send('Invalid request token. Reload your profile and try again.');
  }
  const chunks = [];
  let total = 0;
  let aborted = false;

  req.on('data', (chunk) => {
    if (aborted) return;
    total += chunk.length;
    if (total > MAX_UPLOAD_BYTES) {
      aborted = true;
      res.status(413).send('Choose an image of 5 MB or less.');
      req.destroy();
      return;
    }
    chunks.push(chunk);
  });

  req.on('end', () => {
    if (aborted) return;
    const buffer = Buffer.concat(chunks);
    if (buffer.length < 12) {
      return res.status(400).send('Choose a JPG or PNG image.');
    }
    const isJpeg = buffer[0] === 0xff && buffer[1] === 0xd8 && buffer[2] === 0xff;
    const isPng = buffer[0] === 0x89 && buffer[1] === 0x50 && buffer[2] === 0x4e && buffer[3] === 0x47;
    if (!isJpeg && !isPng) {
      return res.status(400).send('Choose a JPG or PNG image.');
    }
    req.currentUser.avatar = buffer;
    req.currentUser.avatarMime = isPng ? 'image/png' : 'image/jpeg';
    res.status(204).end();
  });

  req.on('error', () => {
    if (!aborted && !res.headersSent) {
      res.status(400).send('Could not read uploaded image.');
    }
  });
});

app.post('/profile/avatar/remove', requireAuth, (req, res) => {
  req.currentUser.avatar = null;
  req.currentUser.avatarMime = 'image/jpeg';
  setFlash(req, { message: 'Profile picture removed.' });
  res.redirect('/profile');
});

// --- Skirmish Routes ---

function buildSkirmishView(req, rivalKey, chosenCards = [], chosenStances = [], result = null, error = null) {
  const selectedRival = RIVAL_BY_NAME[String(rivalKey || 'EMBER').toUpperCase()] || RIVALS[0];
  const owned = inventoryRepo.findCollection(req.currentUser.username)
    .map((e) => e.card)
    .filter((c) => !c.retired);
  const opponent = getRivalTeam(selectedRival);
  return {
    page: 'skirmish',
    selectedRival,
    rivals: RIVALS,
    opponent,
    owned,
    stances: STANCES,
    chosenCards,
    chosenStances,
    teamSize: SKIRMISH_TEAM_SIZE,
    budget: SKIRMISH_BUDGET,
    result,
    error
  };
}

app.get('/skirmish', requireAuth, (req, res) => {
  res.render('skirmish', buildSkirmishView(req, req.query.rival));
});

app.post('/skirmish', requireAuth, (req, res) => {
  const rivalKey = req.body.rival;
  const rawCardIds = Array.isArray(req.body.cardIds) ? req.body.cardIds : (req.body.cardIds ? [req.body.cardIds] : []);
  const rawStances = Array.isArray(req.body.stances) ? req.body.stances : (req.body.stances ? [req.body.stances] : []);
  const chosenCards = rawCardIds.map((v) => Number(v));
  const chosenStances = rawStances.map((v) => String(v || ''));

  const view = buildSkirmishView(req, rivalKey, chosenCards, chosenStances);
  try {
    if (chosenCards.length !== SKIRMISH_TEAM_SIZE || chosenStances.length !== SKIRMISH_TEAM_SIZE) {
      throw new Error('Choose a card and stance for each round.');
    }
    const parsedStances = chosenStances.map((name) => STANCE_BY_NAME[name]);
    if (parsedStances.some((s) => !s)) {
      throw new Error('Choose a card and stance for each round.');
    }
    if (view.opponent.length !== SKIRMISH_TEAM_SIZE) {
      throw new Error('This rival lineup is unavailable.');
    }
    const lineup = chosenCards.map((id, i) => {
      const card = view.owned.find((item) => item.id === id);
      if (!card) {
        throw new Error('Choose active cards from your own collection.');
      }
      return { card, stance: parsedStances[i] };
    });
    view.result = playSkirmish(lineup, view.opponent);
  } catch (err) {
    view.error = err.message;
  }
  res.render('skirmish', view);
});

// --- Admin Routes ---

function validateCardForm(body) {
  const form = {
    name: String(body.name || '').trim(),
    element: String(body.element || '').trim(),
    rarity: String(body.rarity || 'COMMON').trim(),
    attack: Number.parseInt(String(body.attack ?? ''), 10),
    defense: Number.parseInt(String(body.defense ?? ''), 10),
    description: String(body.description || '').trim(),
    artIndex: Number.parseInt(String(body.artIndex ?? ''), 10)
  };
  const fieldErrors = {};
  if (!form.name || form.name.length > 80) fieldErrors.name = 'Enter a card name (1–80 characters).';
  if (!form.element || form.element.length > 30) fieldErrors.element = 'Enter an element (1–30 characters).';
  if (!RARITY_BY_NAME[form.rarity]) fieldErrors.rarity = 'Choose a valid rarity.';
  if (!Number.isInteger(form.attack) || form.attack < 0 || form.attack > 3500) fieldErrors.attack = 'Attack must be 0–3500.';
  if (!Number.isInteger(form.defense) || form.defense < 0 || form.defense > 3500) fieldErrors.defense = 'Defense must be 0–3500.';
  if (!form.description || form.description.length > 600) fieldErrors.description = 'Enter a description (1–600 characters).';
  if (!Number.isInteger(form.artIndex) || form.artIndex < 0 || form.artIndex > LAST_ART_INDEX) {
    fieldErrors.artIndex = `Choose an illustration (0–${LAST_ART_INDEX}).`;
  }
  return { form, fieldErrors };
}

function validatePackForm(body) {
  const form = {
    name: String(body.name || '').trim(),
    description: String(body.description || '').trim(),
    price: Number.parseInt(String(body.price ?? ''), 10),
    cardCount: Number.parseInt(String(body.cardCount ?? ''), 10),
    cover: String(body.cover || 'EMBER').trim()
  };
  const fieldErrors = {};
  if (!form.name || form.name.length > 80) fieldErrors.name = 'Enter a pack name (1–80 characters).';
  if (!form.description || form.description.length > 300) fieldErrors.description = 'Enter a description (1–300 characters).';
  if (!Number.isInteger(form.price) || form.price < 1 || form.price > 10000) fieldErrors.price = 'Price must be 1–10000.';
  if (!Number.isInteger(form.cardCount) || form.cardCount < 1 || form.cardCount > 10) fieldErrors.cardCount = 'Card count must be 1–10.';
  if (!PACK_COVER_BY_NAME[form.cover]) fieldErrors.cover = 'Choose a valid wrapper.';
  return { form, fieldErrors };
}

app.get('/admin', requireAdmin, (req, res) => {
  const q = String(req.query.q || '').trim();
  if (q.length > 80) {
    return res.status(400).render('error', { status: 400, errorMessage: 'Search query is too long.' });
  }
  const p = Number.parseInt(String(req.query.p || '0'), 10) || 0;
  const filtered = filterCards({ query: q, includeRetired: true });
  const cardPage = paginate(filtered, p, 25);
  res.render('admin', {
    page: 'admin',
    cards: cardPage.content,
    cardPage,
    q,
    packs: packsRepo.findAll()
  });
});

app.get('/admin/cards/new', requireAdmin, (_req, res) => {
  res.render('card-form', {
    page: 'admin',
    recordId: null,
    lastArtIndex: LAST_ART_INDEX,
    form: { name: '', element: 'Fire', rarity: 'COMMON', attack: 950, defense: 650, description: '', artIndex: 6 },
    fieldErrors: {}
  });
});

app.get('/admin/cards/:id/edit', requireAdmin, (req, res) => {
  const raw = cardsRepo.findById(req.params.id);
  if (!raw) return res.status(404).render('error', { status: 404, errorMessage: 'Card not found.' });
  const card = enrichCard(raw);
  res.render('card-form', {
    page: 'admin',
    recordId: card.id,
    lastArtIndex: LAST_ART_INDEX,
    form: {
      name: card.name,
      element: card.element,
      rarity: card.rarity.name,
      attack: card.attack,
      defense: card.defense,
      description: card.description,
      artIndex: card.artIndex
    },
    fieldErrors: {}
  });
});

app.post('/admin/cards', requireAdmin, (req, res) => {
  const { form, fieldErrors } = validateCardForm(req.body);
  if (Object.keys(fieldErrors).length > 0) {
    return res.status(400).render('card-form', {
      page: 'admin',
      recordId: null,
      lastArtIndex: LAST_ART_INDEX,
      form,
      fieldErrors
    });
  }
  cardsRepo.create(form);
  setFlash(req, { message: 'Card created.' });
  res.redirect('/admin');
});

app.put('/admin/cards/:id', requireAdmin, (req, res) => {
  const id = Number(req.params.id);
  if (!cardsRepo.findById(id)) {
    return res.status(404).render('error', { status: 404, errorMessage: 'Card not found.' });
  }
  const { form, fieldErrors } = validateCardForm(req.body);
  if (Object.keys(fieldErrors).length > 0) {
    return res.status(400).render('card-form', {
      page: 'admin',
      recordId: id,
      lastArtIndex: LAST_ART_INDEX,
      form,
      fieldErrors
    });
  }
  cardsRepo.update(id, form);
  setFlash(req, { message: 'Card updated.' });
  res.redirect('/admin');
});

app.delete('/admin/cards/:id', requireAdmin, (req, res) => {
  const id = Number(req.params.id);
  if (!cardsRepo.findById(id)) {
    return res.status(404).render('error', { status: 404, errorMessage: 'Card not found.' });
  }
  if (inventoryRepo.existsByCardId(id)) {
    setFlash(req, { error: 'Card cannot be deleted because it exists in a player collection.' });
    return res.redirect('/admin');
  }
  cardsRepo.delete(id);
  setFlash(req, { message: 'Card deleted.' });
  res.redirect('/admin');
});

app.get('/admin/packs/new', requireAdmin, (_req, res) => {
  res.render('pack-form', {
    page: 'admin',
    recordId: null,
    covers: PACK_COVERS,
    form: { name: '', description: '', price: 100, cardCount: 3, cover: 'EMBER' },
    fieldErrors: {}
  });
});

app.get('/admin/packs/:id/edit', requireAdmin, (req, res) => {
  const raw = packsRepo.findById(req.params.id);
  if (!raw) return res.status(404).render('error', { status: 404, errorMessage: 'Pack not found.' });
  const pack = enrichPack(raw);
  res.render('pack-form', {
    page: 'admin',
    recordId: pack.id,
    covers: PACK_COVERS,
    form: {
      name: pack.name,
      description: pack.description,
      price: pack.price,
      cardCount: pack.cardCount,
      cover: pack.cover.name
    },
    fieldErrors: {}
  });
});

app.post('/admin/packs', requireAdmin, (req, res) => {
  const { form, fieldErrors } = validatePackForm(req.body);
  if (Object.keys(fieldErrors).length > 0) {
    return res.status(400).render('pack-form', {
      page: 'admin',
      recordId: null,
      covers: PACK_COVERS,
      form,
      fieldErrors
    });
  }
  packsRepo.create(form);
  setFlash(req, { message: 'Pack created.' });
  res.redirect('/admin');
});

app.put('/admin/packs/:id', requireAdmin, (req, res) => {
  const id = Number(req.params.id);
  if (!packsRepo.findById(id)) {
    return res.status(404).render('error', { status: 404, errorMessage: 'Pack not found.' });
  }
  const { form, fieldErrors } = validatePackForm(req.body);
  if (Object.keys(fieldErrors).length > 0) {
    return res.status(400).render('pack-form', {
      page: 'admin',
      recordId: id,
      covers: PACK_COVERS,
      form,
      fieldErrors
    });
  }
  packsRepo.update(id, form);
  setFlash(req, { message: 'Pack updated.' });
  res.redirect('/admin');
});

app.delete('/admin/packs/:id', requireAdmin, (req, res) => {
  const id = Number(req.params.id);
  if (!packsRepo.findById(id)) {
    return res.status(404).render('error', { status: 404, errorMessage: 'Pack not found.' });
  }
  packsRepo.delete(id);
  setFlash(req, { message: 'Pack deleted.' });
  res.redirect('/admin');
});

// --- Error Handlers ---

app.use((_req, res) => {
  res.status(404).render('error', {
    status: 404,
    errorMessage: 'Page not found.'
  });
});

app.use((err, _req, res, _next) => {
  console.error('[BattleCards] Unexpected error:', err);
  res.status(500).render('error', {
    status: 500,
    errorMessage: 'We could not complete your request.'
  });
});

app.listen(PORT, HOST, () => {
  console.log(`BattleCards running on http://${HOST}:${PORT}`);
});
