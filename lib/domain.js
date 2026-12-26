import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const DATA_DIR = path.join(__dirname, '..', 'data');

export const FIRST_EXPANSION_ART_INDEX = 66;
export const LAST_ART_INDEX = 75;

export const RARITIES = [
  { name: 'COMMON', label: 'Common', cssName: 'common' },
  { name: 'RARE', label: 'Rare', cssName: 'rare' },
  { name: 'SUPER_RARE', label: 'Super Rare', cssName: 'super-rare' },
  { name: 'ULTRA_RARE', label: 'Ultra Rare', cssName: 'ultra-rare' },
  { name: 'SECRET_RARE', label: 'Secret Rare', cssName: 'secret-rare' },
  { name: 'ULTIMATE_RARE', label: 'Ultimate Rare', cssName: 'ultimate-rare' },
  { name: 'ASTRAL_RARE', label: 'Astral Rare', cssName: 'astral-rare' }
];

export const RARITY_BY_NAME = Object.fromEntries(RARITIES.map((r) => [r.name, r]));

export const SALVAGE_VALUES = {
  COMMON: 10,
  RARE: 25,
  SUPER_RARE: 50,
  ULTRA_RARE: 100,
  SECRET_RARE: 200,
  ULTIMATE_RARE: 350,
  ASTRAL_RARE: 500
};

export const FAMILIES = {
  BEAST: { name: 'BEAST', label: 'Beast', symbol: '◆' },
  DRAGON: { name: 'DRAGON', label: 'Dragon', symbol: '▲' },
  WARRIOR: { name: 'WARRIOR', label: 'Warrior', symbol: '✦' },
  CONSTRUCT: { name: 'CONSTRUCT', label: 'Construct', symbol: '⬢' },
  SPIRIT: { name: 'SPIRIT', label: 'Spirit', symbol: '◇' }
};

export const MONSTER_TYPES = {
  DRAGON: 'Dragon',
  BEAST: 'Beast',
  WARRIOR: 'Warrior',
  SPELLCASTER: 'Spellcaster',
  SPIRIT: 'Spirit',
  FIEND: 'Fiend',
  CONSTRUCT: 'Construct',
  MACHINE: 'Machine',
  AQUATIC: 'Aquatic',
  INSECT: 'Insect',
  PLANT: 'Plant',
  REPTILE: 'Reptile',
  UNDEAD: 'Undead',
  CELESTIAL: 'Celestial'
};

export const EFFECTS = {
  NONE: {
    name: 'NONE',
    describe: () => '',
    describeCompact: () => ''
  },
  OVERHEAT: {
    name: 'OVERHEAT',
    describe: (s) => `In Strike, gain ${s} ATK and lose 200 DEF this round.`,
    describeCompact: (s) => `In Strike, gain ${s} ATK and lose 200 DEF.`
  },
  PURSUIT: {
    name: 'PURSUIT',
    describe: (s) => `If your previous monster won, gain ${s} ATK this round.`,
    describeCompact: (s) => `Gain ${s} ATK if your last ally won.`
  },
  RALLY: {
    name: 'RALLY',
    describe: (s) => `On loss, your next ally of this element gains ${s} ATK for its round.`,
    describeCompact: (s) => `On loss, next ally gains ${s} ATK if same element.`
  },
  WARD: {
    name: 'WARD',
    describe: (s) => `In Guard, gain ${s} DEF this round.`,
    describeCompact: (s) => `Gain ${s} DEF in Guard.`
  },
  ROOT: {
    name: 'ROOT',
    describe: (s) => `If your previous monster shared this element, gain ${s} DEF this round.`,
    describeCompact: (s) => `If last ally shares this element, gain ${s} DEF.`
  },
  KINSHIP: {
    name: 'KINSHIP',
    describe: (s) => `If your previous monster shared this creature type, gain ${s} DEF this round.`,
    describeCompact: (s) => `If last ally shares this creature type, gain ${s} DEF.`
  },
  CURSE: {
    name: 'CURSE',
    describe: (s) => `An opposing monster of equal or higher level loses ${s} ATK this round.`,
    describeCompact: (s) => `Equal- or higher-level foes lose ${s} ATK.`
  },
  EXPOSE: {
    name: 'EXPOSE',
    describe: (s) => `An opponent in Guard loses ${s} DEF this round.`,
    describeCompact: (s) => `Foes in Guard lose ${s} DEF.`
  },
  UNDERTOW: {
    name: 'UNDERTOW',
    describe: (s) => `Against Strike, gain ${s} DEF this round.`,
    describeCompact: (s) => `Gain ${s} DEF against Strike.`
  },
  FLOW: {
    name: 'FLOW',
    describe: (s) => `Against Strike, gain ${s} DEF. Against Guard, gain ${s} ATK. Lasts this round.`,
    describeCompact: (s) => `Gain ${s} DEF vs Strike or ${s} ATK vs Guard.`
  },
  VENGEANCE: {
    name: 'VENGEANCE',
    describe: (s) => `If your previous monster lost, gain ${s} ATK this round.`,
    describeCompact: (s) => `Gain ${s} ATK if your last ally lost.`
  }
};

export const PACK_COVERS = [
  { name: 'EMBER', ordinal: 0, label: 'Ember Court', fileName: 'ember', affinity: 'Ember', theme: 'Fire, forges and volcanic beasts', featuredArtIndex: 20 },
  { name: 'TIDE', ordinal: 1, label: 'Tide Archive', fileName: 'tide', affinity: 'Tide', theme: 'Tidal magic and underwater guardians', featuredArtIndex: 35 },
  { name: 'HOLLOW', ordinal: 2, label: 'Hollow Vault', fileName: 'hollow', affinity: 'Hollow', theme: 'Crypt spirits and forgotten relics', featuredArtIndex: 50 },
  { name: 'IRONWOOD', ordinal: 3, label: 'Ironwood March', fileName: 'ironwood', affinity: 'Ironwood', theme: 'Forest beasts and living constructs', featuredArtIndex: 64 },
  { name: 'WRATH', ordinal: 4, label: 'Wrath of the Ancients', fileName: 'wrath', affinity: 'ANCIENT', theme: 'Ancient beasts, forged giants and ruins', featuredArtIndex: 19 },
  { name: 'ASTRAL', ordinal: 5, label: 'Beyond the Astral Veil', fileName: 'astral', affinity: 'ASTRAL', theme: 'Celestial beasts and arcane guardians', featuredArtIndex: 75 },
  { name: 'THRONE', ordinal: 6, label: 'Throne of the Fallen', fileName: 'throne', affinity: 'FALLEN', theme: 'Undead guardians, dark warriors and fallen rulers', featuredArtIndex: 49 }
];

export const PACK_COVER_BY_NAME = Object.fromEntries(PACK_COVERS.map((c) => [c.name, c]));

export const COLLECTION_MILESTONES = [
  { key: 'TEN_CARDS', flag: 1, label: "Collector's first ten", description: 'Collect 10 different active cards.', coins: 100 },
  { key: 'THIRTY_FIVE_CARDS', flag: 2, label: 'Seasoned collector', description: 'Collect 35 different active cards.', coins: 250 },
  { key: 'FIRST_ASTRAL', flag: 4, label: 'First Astral Rare', description: 'Own an Astral Rare card.', coins: 350 },
  { key: 'FIRST_EDITION', flag: 8, label: 'First Edition complete', description: 'Collect every active First Edition and expansion card.', coins: 500 }
];

export const STANCES = [
  { name: 'STRIKE', label: 'Strike', attack: 100, defense: -100 },
  { name: 'BALANCED', label: 'Balanced', attack: 0, defense: 0 },
  { name: 'GUARD', label: 'Guard', attack: -150, defense: 200 }
];

export const STANCE_BY_NAME = Object.fromEntries(STANCES.map((s) => [s.name, s]));

export const RIVALS = [
  { name: 'EMBER', label: 'Ember', slots: [{ artIndex: 6, stance: 'GUARD' }, { artIndex: 15, stance: 'STRIKE' }, { artIndex: 20, stance: 'STRIKE' }] },
  { name: 'IRONWOOD', label: 'Ironwood', slots: [{ artIndex: 54, stance: 'GUARD' }, { artIndex: 60, stance: 'GUARD' }, { artIndex: 65, stance: 'BALANCED' }] },
  { name: 'HOLLOW', label: 'Hollow', slots: [{ artIndex: 36, stance: 'BALANCED' }, { artIndex: 44, stance: 'STRIKE' }, { artIndex: 50, stance: 'BALANCED' }] },
  { name: 'TIDE', label: 'Tide', slots: [{ artIndex: 24, stance: 'GUARD' }, { artIndex: 30, stance: 'BALANCED' }, { artIndex: 34, stance: 'STRIKE' }] }
];

export const RIVAL_BY_NAME = Object.fromEntries(RIVALS.map((r) => [r.name, r]));

export function elementFamilyKey(element) {
  const key = String(element || '').trim().toLowerCase();
  switch (key) {
    case 'fire': return 'ember';
    case 'ice':
    case 'water': return 'tide';
    case 'shadow':
    case 'dark': return 'hollow';
    case 'nature':
    case 'earth': return 'ironwood';
    default: return key;
  }
}

export function elementFamilyLabel(element) {
  switch (elementFamilyKey(element)) {
    case 'ember': return 'Ember';
    case 'tide': return 'Tide';
    case 'hollow': return 'Hollow';
    case 'ironwood': return 'Ironwood';
    default: return String(element || '').trim();
  }
}

function readLines(filename) {
  const content = fs.readFileSync(path.join(DATA_DIR, filename), 'utf8');
  return content.split(/\r?\n/).filter((line) => line.trim() !== '' && !line.trim().startsWith('#'));
}

export const CARD_DESIGNS = new Map();
for (const line of readLines('card-designs.txt')) {
  const fields = line.split('|');
  const artIndex = Number(fields[0]);
  const themes = new Set(fields[4] ? fields[4].split(',').filter(Boolean) : []);
  const exclusive = new Set(fields[5] ? fields[5].split(',').filter(Boolean) : []);
  CARD_DESIGNS.set(artIndex, {
    artIndex,
    name: fields[1],
    family: FAMILIES[fields[2]],
    rarity: RARITY_BY_NAME[fields[3]],
    themes,
    exclusive
  });
}

export const MONSTER_DESIGNS = new Map();
for (const line of readLines('monster-balance.txt')) {
  const fields = line.split('|');
  const artIndex = Number(fields[0]);
  const cardDesign = CARD_DESIGNS.get(artIndex);
  MONSTER_DESIGNS.set(artIndex, {
    artIndex,
    name: cardDesign?.name || '',
    type: MONSTER_TYPES[fields[1]] || fields[1],
    role: fields[2],
    level: Number(fields[3]),
    attack: Number(fields[4]),
    defense: Number(fields[5]),
    effect: EFFECTS[fields[6]] || EFFECTS.NONE,
    strength: Number(fields[7])
  });
}

export function enrichCard(card) {
  const design = card.designIndex != null ? CARD_DESIGNS.get(card.designIndex) : null;
  const fallbackDesign = design || CARD_DESIGNS.get(card.artIndex) || null;
  const monster = card.designIndex != null ? MONSTER_DESIGNS.get(card.designIndex) : null;
  const rarityObj = typeof card.rarity === 'string' ? RARITY_BY_NAME[card.rarity] : card.rarity;
  const familyKey = elementFamilyKey(card.element);
  const effect = monster ? monster.effect : EFFECTS.NONE;
  const effectStrength = monster ? monster.strength : 0;
  const isRetired = Boolean(card.retired);
  const effectText = !isRetired && (familyKey === 'ember' || familyKey === 'tide')
    ? effect.describeCompact(effectStrength)
    : effect.describe(effectStrength);
  const identity = card.designIndex == null ? card.artIndex : card.designIndex;
  const setCode = identity < 6 ? 'OR' : identity < FIRST_EXPANSION_ART_INDEX ? 'FE' : 'FE-X';

  let rank;
  if (monster) {
    rank = monster.level;
  } else {
    const total = card.attack + card.defense;
    if (total >= 4900) rank = 6;
    else if (total >= 4050) rank = 5;
    else if (total >= 3200) rank = 4;
    else if (total >= 2400) rank = 3;
    else if (total >= 1600) rank = 2;
    else rank = 1;
  }

  return {
    ...card,
    rarity: rarityObj || RARITY_BY_NAME.COMMON,
    retired: isRetired,
    elementFamilyKey: familyKey,
    elementFamilyLabel: elementFamilyLabel(card.element),
    family: fallbackDesign?.family || FAMILIES.BEAST,
    setCode,
    creatureType: monster ? monster.type : (fallbackDesign?.family?.label || 'Beast'),
    effect,
    effectStrength,
    effectText,
    effectMonster: effect.name !== 'NONE',
    combatRole: monster ? monster.role : 'Fighter',
    rank
  };
}

export function coverWeight(cover, card) {
  if (card.retired) return 0;
  const design = card.designIndex != null ? CARD_DESIGNS.get(card.designIndex) : null;
  if (!design) return 4;
  if (design.exclusive.size > 0 && !design.exclusive.has(cover.name)) return 0;
  if (design.artIndex === cover.featuredArtIndex) return 12;
  if (
    cover.affinity.toLowerCase() === String(card.element).toLowerCase() ||
    design.themes.has(cover.affinity) ||
    design.exclusive.has(cover.name)
  ) {
    return 8;
  }
  if (design.themes.has('GENERAL')) return 4;
  return card.rarity.name === 'RARE' ? 1 : 0;
}

export function enrichPack(pack) {
  const coverObj = typeof pack.cover === 'string' ? PACK_COVER_BY_NAME[pack.cover] : pack.cover;
  return {
    ...pack,
    cover: coverObj || PACK_COVER_BY_NAME.EMBER,
    retired: Boolean(pack.retired)
  };
}

export function loadSeedCardRows() {
  const starter = readLines('starter-cards.txt').map((line, i) => ({ line, artIndex: 6 + i }));
  const expansion = readLines('expansion-cards.txt').map((line, i) => ({ line, artIndex: FIRST_EXPANSION_ART_INDEX + i }));
  return [...starter, ...expansion].map(({ line, artIndex }) => {
    const fields = line.split('|');
    const design = CARD_DESIGNS.get(artIndex);
    const monster = MONSTER_DESIGNS.get(artIndex);
    if (!design || design.name !== fields[0]) {
      throw new Error(`Missing design for ${fields[0]}`);
    }
    return {
      name: fields[0],
      element: fields[1],
      rarity: design.rarity.name,
      attack: monster ? monster.attack : Number(fields[2]),
      defense: monster ? monster.defense : Number(fields[3]),
      description: fields[4],
      artIndex,
      designIndex: artIndex,
      retired: false
    };
  });
}
