# Tactical Duel 6.0

BattleCards retains its own illustrations, names, archetypes, card rules and interface.
Research references: [Konami Speed Duel tutorial](https://www.yugioh-card.com/eu/play/speed-duel-tutorials/speed-duel-tutorial-part-1/) and [Speed Duel FAQ](https://img.yugioh-card.com/ygo_cms/ygo/all/uploads/Yu-Gi-Oh-Speed-Duel-FAQ-EN.pdf); [Duel Links Meta — card usage/deck examples](https://www.duellinksmeta.com/cards/Forbidden%20Chalice). The first two describe short-format field sizes and opening hands; the latter illustrates effect interruption as a strategic resource. We used general tactical principles (summon limits, positioning, removal, counterplay and HP or card costs), not copied cards, graphics or game assets.

## Rules

- Recommended deck size: 20–30; compact saved decks of 6–19 remain compatible. Minimum monsters: max(4, half the deck rounded up); maximum three owned copies per identity. The opponent uses the same deck size.
- 6000 starting HP; four opening cards; six cards in hand maximum; three monster zones and three shared Magic/Trap zones. No energy resource in the production tactical duel.
- Draw, Deployment, Battle, End. Normal summon once per side turn: levels 1–4 require no tribute; 5–6 require one; 7–8 require two. A tribute sends a monster to discard without destroying it. The player explicitly selects which occupied zones to tribute. A chosen destination can be freed by the same tribute.
- Familiar and Reinforce can allow an extra special summon of a low-level monster. Recruit and revival can also use the shared special summon allowance (one per side turn). Effects have individual once-per-turn/round limits, and the matching ally search, Channel and premium draw effects share a bonus-draw limit.
- Monsters can attack on their summoning turn, except the opening player's first turn. Attack stance is vertical; Defense is horizontal. On the summoning turn, position cannot be changed. On later Deployment phases a monster can change position once.
- Attack vs Attack: losing monster is destroyed and the losing core takes the difference; both fall on equal ATK. Attack vs Defense: a winning attacker destroys the defender, but normally does not deal core damage; a losing attacker deals no damage and its own core takes the difference. Pierce can break that rule. Direct attacks require an empty opposing monster field.
- Magic cards have activation conditions, targets or HP costs; each identity can activate once per turn. Traps are set face-down; arm or hold them to control automatic reactions. One combat trap per attack. Counter and summoning reactions are separate from combat traps.
- Redraw is available once before the first action. Exchange discards a card and draws one for 500 HP once per deployment. When the hand is full the next draw remains in the deck. An attempted draw from an empty deck ends the duel. The round limit is 40.
- Undo is allowed for a reversible placement or position action before information is revealed, and restores discarded tribute cards and summon permissions. Searches, irreversible HP effects, resolved traps and completed attacks cannot be undone.
- No Extra Deck, full chain editor, fusion/synchro system, field spell slot or direct replication of another game's proprietary cards. The separate three-round Quick Clash continues using its original rank rules.

## Design intent

- Ember: attack pressure, formation and support removal, at the cost of a fragile offense.
- Tide: search, position control, return effects and special summon tempo.
- Hollow: discard recovery, ambush, effect suppression, disruption and recruit.
- Ironwood: defense formations, protection, sustaining and counterattacking.

Every active monster has a real effect. Support cards are Neutral in PostgreSQL; their visible card type is Magic or Trap. The original pack theme is retained as metadata for booster distribution and is not an element of a support card. Relay and Salvage can find any Magic/Trap in a tactical duel; matching-element conditions check monsters.

Deck Builder shows the 0/1/2-tribute curve, opening probability, card types and monster affinity. Suggested full deck: 65–75% monsters and 25–35% support; include several level 1–4 starters, special summon enablers and only a few high-level finishers. Rarity does not guarantee combat superiority.

## Data migrations and validation

- V15 updates support cards to Neutral and adds a database constraint. Monster balance updates are keyed by stable design index only on unchanged prior stats; backups preserve the original values and IDs.
- V16 tunes cross-archetype matchups. Custom stats and retired cards are preserved. Collection, deck, battle and opening references retain their IDs. Seed data applies historical balance in order when new catalogue rows are inserted after Flyway, so fresh install and upgrades agree.
- All 107 unit and integration tests passed, including the new tactical rules and migrations. The full integration suite validates actual PostgreSQL data for all 70 active monster designs, the 24 supports, stable identity, preserved custom values, CRUD and arena rendering. Legacy energy tests use explicit legacy rules; the production arena defaults to tactical rules.
- Current diagnostic simulator: 48 deterministic seeds per matchup, four archetypes on each side, three sizes (20/25/30), 2,304 completed games, checks card conservation and state validity on each action. A scripted player plays vs production HARD AI; the scripted policy and first-player advantage mean these are not competitive PvP win rates.

| Deck size | Ember wins | Tide wins | Hollow wins | Ironwood wins | Mean rounds |
|---|---:|---:|---:|---:|---:|
| 20 | 62.5% | 64.6% | 51.6% | 64.1% | 8.24 |
| 25 | 63.5% | 66.7% | 54.7% | 57.8% | 8.97 |
| 30 | 61.5% | 53.1% | 50.5% | 64.6% | 9.18 |

All 2,304 games terminated. Baseline Ember reached 76.6% at size 20 while Ironwood reached 46.9%; tuning brought their results closer. Hollow remains the lower-scoring archetype and merits further human playtesting. Full balance cannot be certified on a fixed scripted policy alone.

Browser smoke test (1280×720) verified the full arena and hand fit the viewport, Magic placement, HP-cost Exchange, opponent turn and draw, click and drag-and-drop placement, Attack/Defense dialog, horizontal Defense and Undo. No browser console errors were observed. Tribute selection and invalid tribute masks are covered by deterministic server-side tests.

## Monster catalogue

The table documents default (unmodified) stats and effect identifiers. The authoritative effect descriptions live in MonsterDesign.java and the implementation is ArenaMatch.java. Strength is the effect-specific parameter (damage, stat modifier, maximum level or count).
 
| ID | Card | Monster element | Lv | ATK | DEF | Tribute | Effect | Strength |
|---:|---|---|---:|---:|---:|---:|---|---:|
| 6 | Lantern Imp | Ember | 1 | 400 | 850 | 0 | RECRUIT | 2 |
| 7 | Ash Hound | Ember | 2 | 1250 | 450 | 0 | PURSUIT | 250 |
| 8 | Cinder Moth | Ember | 1 | 550 | 900 | 0 | BACKLASH | 350 |
| 9 | Furnace Rat | Ember | 2 | 1200 | 650 | 0 | VANGUARD | 200 |
| 10 | Sootbound Squire | Ember | 2 | 650 | 1300 | 0 | MEDITATE | 300 |
| 11 | Hearth Wisp | Ember | 2 | 550 | 1150 | 0 | REFUND | 1 |
| 12 | Kiln Jackal | Ember | 3 | 1450 | 850 | 0 | VENGEANCE | 300 |
| 13 | Brass Salamander | Ember | 3 | 950 | 1600 | 0 | KINSHIP | 300 |
| 14 | Coalwing Harrier | Ember | 3 | 1450 | 550 | 0 | OVERHEAT | 200 |
| 15 | Ember Duelist | Ember | 4 | 1600 | 1150 | 0 | EXPOSE | 300 |
| 16 | Magma Tortoise | Ember | 4 | 1050 | 1850 | 0 | UNDERTOW | 300 |
| 17 | Ashglass Oracle | Ember | 4 | 1400 | 1500 | 0 | CURSE | 400 |
| 18 | Crownforge Giant | Ember | 5 | 1900 | 2100 | 1 | HARMONY | 300 |
| 19 | Furnace Seraph | Ember | 5 | 2100 | 1200 | 1 | PIERCE | 500 |
| 20 | Sunvault Wyrm | Ember | 7 | 2600 | 1600 | 2 | PURGE | 1 |
| 21 | Shell Courier | Tide | 2 | 850 | 1150 | 0 | SEARCH | 3 |
| 22 | Reed Lurker | Tide | 2 | 1100 | 1100 | 0 | FAMILIAR | 1 |
| 23 | Salt Finch | Tide | 2 | 1150 | 750 | 0 | VANGUARD | 250 |
| 24 | Foam Sprite | Tide | 1 | 450 | 1000 | 0 | CHANNEL | 1 |
| 25 | Silt Scout | Tide | 2 | 950 | 1100 | 0 | RECALL | 3 |
| 26 | Canal Toad | Tide | 2 | 450 | 1450 | 0 | ANCHOR | 1 |
| 27 | Pearl Watcher | Tide | 3 | 900 | 1550 | 0 | WELLSPRING | 350 |
| 28 | Riptide Stag | Tide | 3 | 1500 | 1050 | 0 | BOND | 250 |
| 29 | Kelp Bladesmith | Tide | 3 | 1550 | 1100 | 0 | HUNTER | 600 |
| 30 | Brine Seer | Tide | 3 | 1350 | 1350 | 0 | CHANNEL | 1 |
| 31 | Drowned Librarian | Tide | 4 | 1450 | 1450 | 0 | CURSE | 350 |
| 32 | Squall Manta | Tide | 4 | 1800 | 1150 | 0 | PIERCE | 350 |
| 33 | Abalone Colossus | Tide | 5 | 1700 | 2450 | 1 | LOCKDOWN | 250 |
| 34 | Glasswake Leviathan | Tide | 7 | 2600 | 1700 | 2 | CURSE | 450 |
| 35 | Moonwell Sovereign | Tide | 6 | 2100 | 2150 | 1 | RECALL | 4 |
| 36 | Moss Candle | Hollow | 1 | 350 | 850 | 0 | RECLAIM | 2 |
| 37 | Chalk Skitter | Hollow | 2 | 850 | 950 | 0 | CURSE | 350 |
| 38 | Bell Crow | Hollow | 2 | 1050 | 800 | 0 | RELAY | 1 |
| 39 | Dustbound Page | Hollow | 2 | 500 | 1150 | 0 | RECRUIT | 2 |
| 40 | Gutter Shade | Hollow | 2 | 850 | 800 | 0 | AMBUSH | 400 |
| 41 | Grave Cricket | Hollow | 1 | 750 | 900 | 0 | MEDITATE | 300 |
| 42 | Crypt Locksmith | Hollow | 3 | 1450 | 950 | 0 | EXPOSE | 300 |
| 43 | Veil Lynx | Hollow | 3 | 1550 | 850 | 0 | VENGEANCE | 350 |
| 44 | Oxbone Herald | Hollow | 3 | 1100 | 1300 | 0 | RECLAIM | 3 |
| 45 | Dusk Mummer | Hollow | 3 | 1500 | 1350 | 0 | BREACH | 1 |
| 46 | Mirror Warden | Hollow | 4 | 1400 | 1750 | 0 | AMBUSH | 350 |
| 47 | Ossuary Elk | Hollow | 4 | 1700 | 1450 | 0 | HARMONY | 250 |
| 48 | Inkstone Golem | Hollow | 5 | 1650 | 2300 | 1 | BACKLASH | 500 |
| 49 | Nightglass Weaver | Hollow | 5 | 2150 | 1500 | 1 | CURSE | 400 |
| 50 | Bellcrypt Regent | Hollow | 7 | 2600 | 1850 | 2 | RECRUIT | 4 |
| 51 | Thorn Runner | Ironwood | 2 | 1100 | 1050 | 0 | BOND | 300 |
| 52 | Bark Beetle | Ironwood | 1 | 400 | 1100 | 0 | WARD | 350 |
| 53 | Flint Hare | Ironwood | 2 | 1300 | 750 | 0 | VANGUARD | 250 |
| 54 | Pollen Sentry | Ironwood | 2 | 550 | 1200 | 0 | BASTION | 300 |
| 55 | Root Fox | Ironwood | 2 | 1300 | 1150 | 0 | FAMILIAR | 1 |
| 56 | Sapling Smith | Ironwood | 2 | 850 | 1050 | 0 | REFUND | 1 |
| 57 | Bracken Archer | Ironwood | 3 | 1650 | 1300 | 0 | BREACH | 1 |
| 58 | Verdigris Boar | Ironwood | 3 | 1450 | 1650 | 0 | HARMONY | 300 |
| 59 | Pinebound Swordsman | Ironwood | 3 | 1600 | 1250 | 0 | BOND | 300 |
| 60 | Copper Badger | Ironwood | 3 | 1100 | 1600 | 0 | MEDITATE | 350 |
| 61 | Canopy Sentinel | Ironwood | 4 | 1550 | 1800 | 0 | BASTION | 300 |
| 62 | Alloy Ram | Ironwood | 4 | 1500 | 1900 | 0 | ANCHOR | 1 |
| 63 | Orchard Bastion | Ironwood | 5 | 1850 | 2300 | 1 | HARMONY | 300 |
| 64 | Mistral Hart | Ironwood | 5 | 2250 | 1700 | 1 | DRAIN | 450 |
| 65 | Tangleroot Behemoth | Ironwood | 8 | 2600 | 2600 | 2 | BASTION | 350 |
| 66 | Kiln Tinker | Ember | 2 | 700 | 1050 | 0 | REFUND | 1 |
| 67 | Glassfin Runner | Tide | 2 | 1150 | 650 | 0 | FAMILIAR | 1 |
| 68 | Briar Lantern | Ironwood | 2 | 550 | 1250 | 0 | RELAY | 1 |
| 69 | Vault Scribe | Hollow | 3 | 1150 | 1300 | 0 | RELAY | 1 |
| 70 | Cinder Bison | Ember | 5 | 2150 | 1000 | 1 | OVERHEAT | 250 |
| 71 | Floodgate Sentry | Tide | 4 | 1100 | 1850 | 0 | ANCHOR | 1 |
| 72 | Barrow Harpist | Hollow | 4 | 1300 | 1550 | 0 | SALVAGE | 1 |
| 73 | Grove Ironclad | Ironwood | 5 | 1850 | 2250 | 1 | WELLSPRING | 550 |
| 74 | Caldera Astronomer | Ember | 5 | 2100 | 1550 | 1 | PURGE | 1 |
| 75 | Starfall Nautilus | Tide | 8 | 2450 | 2400 | 2 | LOCKDOWN | 450 |

## Magic & Trap catalogue

All 24 cards are Neutral. Magic: Normal or Continuous. Trap: Reaction or Counter. The descriptions below are generated from the current ArenaTactic enum.

| Card | Kind | Rule |
|---|---|---|
| War Chant | MAGIC | Next attack: +350 ATK (+450 for an Ember attacker). |
| Mending Sigil | MAGIC | Heal up to 550 core HP (850 with a Tide ally in Guard). |
| Tidal Insight | MAGIC | Draw one card. With a Tide ally, pay 700 core HP to draw two instead if the shared bonus-draw limit is unused and hand space permits. |
| Ember Pulse | MAGIC | Deal 300 core damage (450 with an Ember ally in Strike), or pay 500 core HP to destroy one opposing support card. Counter traps may react. |
| Aegis Seal | TRAP | Absorb up to 650 core damage from the next damaging attack. |
| Snare Rune | TRAP | Next attack that threatens your monster: reduce the attacker's ATK by 450 for that clash. |
| Mirror Ward | TRAP | Next direct attack: absorb up to 1100 damage and deal 250 damage back. |
| Thorn Rebuke | TRAP | When your Guard monster is attacked, deal 400 core damage. An Ironwood Guard also weakens the attacker by 350 ATK. |
| Forged Momentum | MAGIC | Your next attack against Guard gains 150 ATK and up to 250 piercing damage; an Ember attacker gains 250 ATK and up to 400 Pierce instead. Does not stack with innate Pierce. |
| Cinder Covenant | MAGIC | With at least two allied monsters, each ally in Strike gains 200 ATK for its next clash (350 if Ember). Does not stack with Rally. |
| Current Compass | MAGIC | Search the first monster of level 2 or lower; with a Tide ally, search a matching Tide monster of level 3 or lower instead. Uses the shared bonus-draw limit. |
| Mist Gate | MAGIC | Return an opposing level 2 or lower monster to hand for 350 HP. With a Tide ally, return level 3 or lower without the HP cost. Shares Recall limit; Anchor resists. |
| Grave Lantern | MAGIC | Recover the latest monster of level 2 or lower from discard. With a Hollow ally and room, revive a Hollow target in Guard instead using the special summon limit. Shared recovery limit. |
| Veil Pact | MAGIC | Choose an enemy monster; force it into Guard, seal its monster effect and weaken it by 350 ATK/DEF until its next clash. Pay 400 HP unless you control Hollow. |
| Verdant Bulwark | MAGIC | While set, Ironwood allies in Guard gain 250 DEF. Discard after the first Ironwood Guard is attacked. |
| Thorn Rebirth | MAGIC | With an Ironwood ally in Guard, recover the latest Ironwood monster of level 3 or lower from discard and heal 300 HP. Shares the recovery limit. |
| Ashen Ambush | TRAP | When an attack threatens your monster, reduce the attacking monster ATK by 350 for that clash. If your threatened ally is Ember, also deal 200 core damage. |
| Furnace Echo | TRAP | When an enemy Magic targets one of your support cards for destruction, cancel that removal and deal 250 core damage. Consumes this trap instead. |
| Riptide Bind | TRAP | When an opposing level 7 or higher monster attacks, interrupt the attack and force it into Guard. With a Tide ally, this also affects level 4 or higher attackers. |
| Undertow Gate | TRAP | When a level 3 or lower monster attacks your Tide Guard, return the attacker to hand after the clash if it survives and its hand has room. Anchor can resist. |
| Phantom Toll | TRAP | When your rival summons a level 7 or higher monster, deal 350 core damage and weaken it by 250 ATK/DEF for its next clash. With Hollow, this reacts to level 5 or higher. |
| Crypt Reversal | TRAP | When an attack threatens your monster, add 450 to its compared combat stat for that clash (650 if Hollow). |
| Rootsnare | TRAP | When an attack threatens your Ironwood Guard, reduce attacker ATK by 450 for this clash. If it survives, weaken its ATK and DEF by 200 for its next clash. |
| Canopy Sanctuary | TRAP | When your Guard monster is attacked, gain 250 DEF for the clash. An Ironwood Guard gains 350 DEF instead and heals 300 HP after the clash if you survive. |
