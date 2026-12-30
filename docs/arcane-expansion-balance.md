# Arcane Arsenal II — BattleCards tactical expansion

## Design principles

The expansion builds on the [full-deck rules](arena-decks-v4.md) and [previous catalogue review](card-balance-v3.md). Konami's official [Speed Duel tutorial](https://www.yugioh-card.com/eu/play/speed-duel-tutorials/speed-duel-tutorial-part-1/) and [Duel Links structure deck guide](https://www.konami.com/yugioh/duel_links/en/box/sd-legendary_warriors/) illustrate concise deckbuilding, conditional effects and complementary cards. BattleCards retains its own artwork, card identities, energy system and automatic reaction windows. It uses no reproduced game assets or exact card rules.

- Ember: proactive attack, formation bonuses and pressure on Guard or opposing support.
- Tide: selective search, tempo, recall and counters to higher-level threats.
- Hollow: recursion, temporary weakening and disruption of high-level deployments.
- Ironwood: durable formation, Guard support, recovery and counterattacking with a mixed stance.
- The 70 active monsters use a range of levels and roles; 66 have effects, and four are vanilla creatures deliberately kept as straightforward bodies. Rarity is a collectible distinction, not a combat multiplier. The six retired designs remain available to owners but are excluded from booster/rival pools.
- Effects with a bonus draw, return, or recovery share a side-specific limit. Powerful reactions are conditional, traps only resolve once per attack, and public combat previews exclude unrevealed traps.
- The eight established support cards retain their general-purpose roles; the new sixteen trade flexibility for stronger situational payoffs. All 24 are obtainable through booster pools, with an advantage for related elements.

## New monster mechanics

| Mechanic | Payoff and counterplay |
|---|---|
| Meditate | Guard bonus only while support is set; remove support or force a different stance. |
| Vanguard | Attack bonus while another matching ally is in Strike; break the formation. |
| Harmony | Matching ally in opposite stance grants the active stance's stat bonus; disrupt either side. |
| Anchor | Guard with matching ally resists forced return, but not ordinary destruction. |
| Breach | Successful attack against a monster can break one enemy support per turn with a matching ally. |
| Relay | Deployment with a matching ally searches matching support using the shared bonus-draw limit. |

## Complete support catalogue

| Art ID | Kind | Card | Element | Rarity | Energy | Rule |
|---:|---|---|---|---|---:|---|
| 76 | MAGIC | War Chant | Ember | COMMON | 1 | Next attack: +350 ATK (+450 for an Ember attacker). |
| 77 | MAGIC | Mending Sigil | Tide | COMMON | 2 | Heal up to 550 core HP (850 with a Tide ally in Guard). |
| 78 | MAGIC | Tidal Insight | Tide | RARE | 1 | Draw 1. With a Tide ally, 1 extra energy and room for two cards, draw 2 if the shared Channel/Search bonus is unused. Once per turn. |
| 79 | MAGIC | Ember Pulse | Ember | SUPER_RARE | 2 | Deal 300 core damage (450 with an Ember ally in Strike), or destroy one opposing Magic/Trap without triggering it. |
| 80 | TRAP | Aegis Seal | Hollow | COMMON | 1 | Absorb up to 650 core damage from the next damaging attack. |
| 81 | TRAP | Snare Rune | Hollow | RARE | 1 | Next attack that threatens your monster: reduce the attacker's ATK by 450 for that clash. |
| 82 | TRAP | Mirror Ward | Hollow | SUPER_RARE | 2 | Next direct attack: absorb up to 1100 damage and deal 250 damage back. |
| 83 | TRAP | Thorn Rebuke | Ironwood | RARE | 1 | When your Guard monster is attacked, deal 400 core damage. An Ironwood Guard also weakens the attacker by 350 ATK. |
| 84 | MAGIC | Forged Momentum | Ember | RARE | 1 | Your next Ember attack against Guard gains 250 ATK and up to 400 piercing damage. Does not stack with innate Pierce. |
| 85 | MAGIC | Cinder Covenant | Ember | SUPER_RARE | 2 | With at least two Ember allies, each Ember ally gains 350 ATK for its next clash (does not stack with Rally). |
| 86 | MAGIC | Current Compass | Tide | COMMON | 1 | With a Tide ally, search the first Tide monster of level 3 or lower. Uses the shared bonus-draw limit. |
| 87 | MAGIC | Mist Gate | Tide | SUPER_RARE | 2 | With a Tide ally, return the highest-level opposing monster of level 3 or lower to hand. Shares Recall's once-per-turn limit; Anchor can resist. |
| 88 | MAGIC | Grave Lantern | Hollow | COMMON | 1 | Recover the latest Hollow monster of level 2 or lower from discard. Shares the once-per-round recovery limit. |
| 89 | MAGIC | Veil Pact | Hollow | RARE | 2 | With a Hollow ally, the strongest opposing monster loses 350 ATK and DEF for its next clash. Does not stack. |
| 90 | MAGIC | Verdant Bulwark | Ironwood | COMMON | 1 | While set, Ironwood allies in Guard gain 250 DEF. Discard after the first Ironwood Guard is attacked. |
| 91 | MAGIC | Thorn Rebirth | Ironwood | RARE | 2 | With an Ironwood ally in Guard, recover the latest Ironwood monster of level 3 or lower from discard and heal 300 HP. Shares the recovery limit. |
| 92 | TRAP | Ashen Ambush | Ember | COMMON | 1 | When an attack threatens an Ember ally, reduce the attacker ATK by 350 for that clash and deal 200 core damage. |
| 93 | TRAP | Furnace Echo | Ember | RARE | 1 | When an enemy Magic targets one of your support cards for destruction, cancel that removal and deal 250 core damage. Consumes this trap instead. |
| 94 | TRAP | Riptide Bind | Tide | COMMON | 1 | When a level 4 or higher monster attacks while you control a Tide ally, reduce its ATK by 500 for that clash. |
| 95 | TRAP | Undertow Gate | Tide | SUPER_RARE | 2 | When a level 3 or lower monster attacks your Tide Guard, return the attacker to hand after the clash if it survives and its hand has room. Anchor can resist. |
| 96 | TRAP | Phantom Toll | Hollow | RARE | 1 | When an enemy deploys a level 5 or higher monster while you control Hollow, deal 350 core damage and weaken the new monster by 250 ATK and DEF for its next clash. |
| 97 | TRAP | Crypt Reversal | Hollow | SUPER_RARE | 2 | When an attack threatens a Hollow ally, add 650 to its compared combat stat for that clash. |
| 98 | TRAP | Rootsnare | Ironwood | RARE | 2 | When an attack threatens your Ironwood Guard, reduce attacker ATK by 450 for this clash. If it survives, weaken its ATK and DEF by 200 for its next clash. |
| 99 | TRAP | Canopy Sanctuary | Ironwood | SUPER_RARE | 2 | When your Ironwood Guard is attacked, gain 350 DEF for that clash, then heal up to 300 core HP if you survive. |

The two original illustrated sprite atlases cover art IDs 84–91 (Magic) and 92–99 (Trap), mapped individually in `cards.css`. The compact card face uses the short rule; the card inspector shows the complete rules.

## Complete monster catalogue review

Default catalogue values before stance, conditional bonuses and opponent effects. The active roster is not uniformly inflated: reliable vanilla bodies retain their role; conditional effects pay for flexibility with lower raw stats or restrictions. The V14 database migration changes 21 existing default ATK/DEF pairs, keyed by stable design identity, with a backup and exclusion of retired or administrator-customized stats. Effect and role definitions are loaded from `monster-balance.txt`.

| Design ID | Monster | Role | Level | ATK | DEF | Effect | Strength | Status |
|---:|---|---|---:|---:|---:|---|---:|---|
| 0 | Inferno Dragon | Boss | 6 | 2250 | 1500 | PIERCE | 650 | Retired |
| 1 | Phantom Knight | Disruptor | 4 | 1350 | 1500 | CURSE | 500 | Retired |
| 2 | Frost Titan | Wall | 5 | 1450 | 2200 | UNDERTOW | 300 | Retired |
| 3 | Forest Guardian | Protector | 5 | 1500 | 2050 | BASTION | 400 | Retired |
| 4 | Bone Warrior | Fighter | 3 | 1500 | 1250 | NONE | 0 | Retired |
| 5 | Celestial Phoenix | Boss | 6 | 2100 | 1750 | DRAIN | 650 | Retired |
| 6 | Lantern Imp | Support | 1 | 400 | 650 | RALLY | 300 | Active |
| 7 | Ash Hound | Attacker | 2 | 1150 | 450 | PURSUIT | 150 | Active |
| 8 | Cinder Moth | Disruptor | 1 | 550 | 800 | BACKLASH | 250 | Active |
| 9 | Furnace Rat | Attacker | 2 | 1150 | 650 | VANGUARD | 200 | Active |
| 10 | Sootbound Squire | Protector | 2 | 650 | 1200 | MEDITATE | 300 | Active |
| 11 | Hearth Wisp | Support | 2 | 550 | 1050 | REFUND | 1 | Active |
| 12 | Kiln Jackal | Attacker | 3 | 1400 | 850 | VENGEANCE | 350 | Active |
| 13 | Brass Salamander | Protector | 3 | 900 | 1500 | KINSHIP | 300 | Active |
| 14 | Coalwing Harrier | Glass cannon | 3 | 1350 | 550 | OVERHEAT | 200 | Active |
| 15 | Ember Duelist | Disruptor | 4 | 1650 | 1150 | EXPOSE | 350 | Active |
| 16 | Magma Tortoise | Wall | 4 | 1050 | 1850 | UNDERTOW | 300 | Active |
| 17 | Ashglass Oracle | Disruptor | 4 | 1350 | 1450 | CURSE | 450 | Active |
| 18 | Crownforge Giant | Protector | 5 | 1650 | 1950 | HARMONY | 300 | Active |
| 19 | Furnace Seraph | Attacker | 5 | 1950 | 1000 | PIERCE | 450 | Active |
| 20 | Sunvault Wyrm | Boss | 6 | 2150 | 1450 | OVERHEAT | 250 | Active |
| 21 | Shell Courier | Support | 2 | 850 | 1100 | SEARCH | 2 | Active |
| 22 | Reed Lurker | Fighter | 2 | 1000 | 1050 | NONE | 0 | Active |
| 23 | Salt Finch | Attacker | 2 | 1050 | 700 | VANGUARD | 250 | Active |
| 24 | Foam Sprite | Support | 1 | 450 | 950 | CHANNEL | 1 | Active |
| 25 | Silt Scout | Disruptor | 2 | 900 | 1050 | RECALL | 2 | Active |
| 26 | Canal Toad | Wall | 2 | 400 | 1400 | ANCHOR | 1 | Active |
| 27 | Pearl Watcher | Protector | 3 | 850 | 1550 | ROOT | 350 | Active |
| 28 | Riptide Stag | Attacker | 3 | 1500 | 1050 | BOND | 250 | Active |
| 29 | Kelp Bladesmith | Hunter | 3 | 1650 | 1000 | HUNTER | 500 | Active |
| 30 | Brine Seer | Support | 3 | 1350 | 1300 | CHANNEL | 1 | Active |
| 31 | Drowned Librarian | Disruptor | 4 | 1350 | 1450 | CURSE | 400 | Active |
| 32 | Squall Manta | Attacker | 4 | 1850 | 1100 | PIERCE | 400 | Active |
| 33 | Abalone Colossus | Wall | 5 | 1500 | 2300 | NONE | 0 | Active |
| 34 | Glasswake Leviathan | Boss | 6 | 2250 | 1500 | CURSE | 400 | Active |
| 35 | Moonwell Sovereign | Boss | 5 | 1800 | 1950 | RECALL | 4 | Active |
| 36 | Moss Candle | Support | 1 | 300 | 750 | RECLAIM | 2 | Active |
| 37 | Chalk Skitter | Disruptor | 2 | 800 | 850 | CURSE | 350 | Active |
| 38 | Bell Crow | Support | 2 | 1000 | 750 | RELAY | 1 | Active |
| 39 | Dustbound Page | Support | 2 | 500 | 1050 | RALLY | 400 | Active |
| 40 | Gutter Shade | Disruptor | 2 | 800 | 750 | AMBUSH | 350 | Active |
| 41 | Grave Cricket | Protector | 1 | 750 | 850 | MEDITATE | 250 | Active |
| 42 | Crypt Locksmith | Disruptor | 3 | 1250 | 950 | EXPOSE | 350 | Active |
| 43 | Veil Lynx | Attacker | 3 | 1400 | 800 | VENGEANCE | 400 | Active |
| 44 | Oxbone Herald | Support | 3 | 1000 | 1200 | RECLAIM | 2 | Active |
| 45 | Dusk Mummer | Disruptor | 3 | 1450 | 1300 | BREACH | 1 | Active |
| 46 | Mirror Warden | Protector | 4 | 1150 | 1700 | AMBUSH | 450 | Active |
| 47 | Ossuary Elk | Fighter | 4 | 1650 | 1450 | HARMONY | 250 | Active |
| 48 | Inkstone Golem | Wall | 5 | 1400 | 2100 | BACKLASH | 550 | Active |
| 49 | Nightglass Weaver | Disruptor | 5 | 1850 | 1350 | CURSE | 500 | Active |
| 50 | Bellcrypt Regent | Boss | 6 | 2200 | 1750 | RECLAIM | 3 | Active |
| 51 | Thorn Runner | Support | 2 | 1000 | 1050 | BOND | 300 | Active |
| 52 | Bark Beetle | Protector | 1 | 400 | 1050 | WARD | 300 | Active |
| 53 | Flint Hare | Attacker | 2 | 1100 | 700 | VANGUARD | 250 | Active |
| 54 | Pollen Sentry | Protector | 2 | 500 | 1150 | BASTION | 300 | Active |
| 55 | Root Fox | Fighter | 2 | 1200 | 1100 | NONE | 0 | Active |
| 56 | Sapling Smith | Support | 2 | 900 | 950 | REFUND | 1 | Active |
| 57 | Bracken Archer | Disruptor | 3 | 1550 | 1300 | BREACH | 1 | Active |
| 58 | Verdigris Boar | Fighter | 3 | 1300 | 1600 | HARMONY | 300 | Active |
| 59 | Pinebound Swordsman | Fighter | 3 | 1550 | 1250 | BOND | 350 | Active |
| 60 | Copper Badger | Protector | 3 | 1050 | 1550 | MEDITATE | 350 | Active |
| 61 | Canopy Sentinel | Wall | 4 | 1500 | 1800 | BASTION | 350 | Active |
| 62 | Alloy Ram | Wall | 4 | 1500 | 1850 | ANCHOR | 1 | Active |
| 63 | Orchard Bastion | Protector | 5 | 1500 | 2050 | HARMONY | 350 | Active |
| 64 | Mistral Hart | Fighter | 5 | 2200 | 1600 | DRAIN | 450 | Active |
| 65 | Tangleroot Behemoth | Boss | 6 | 2200 | 2200 | BASTION | 400 | Active |
| 66 | Kiln Tinker | Support | 2 | 650 | 1000 | REFUND | 1 | Active |
| 67 | Glassfin Runner | Attacker | 2 | 1100 | 550 | BOND | 200 | Active |
| 68 | Briar Lantern | Support | 2 | 500 | 1150 | RELAY | 1 | Active |
| 69 | Vault Scribe | Support | 3 | 1000 | 1250 | RELAY | 1 | Active |
| 70 | Cinder Bison | Attacker | 5 | 2100 | 850 | NONE | 0 | Active |
| 71 | Floodgate Sentry | Wall | 4 | 1000 | 1800 | ANCHOR | 1 | Active |
| 72 | Barrow Harpist | Support | 4 | 1250 | 1450 | SALVAGE | 1 | Active |
| 73 | Grove Ironclad | Protector | 5 | 1550 | 2000 | KINSHIP | 350 | Active |
| 74 | Caldera Astronomer | Disruptor | 5 | 1750 | 1350 | EXPOSE | 450 | Active |
| 75 | Starfall Nautilus | Boss | 6 | 2100 | 1950 | FLOW | 350 | Active |

## Match simulation

The reproducible tool `tools/ArenaBalanceSimulation.java` plays scripted player decisions against the production HARD AI. Run with arguments `48 20`, `48 25` and `48 30` to reproduce 48 shuffled trials per matchup (four factions on each side). It verifies card conservation at each player action and at completion. These results estimate the behavior of the generated decks and scripted policies; they are not human or competitive win rates.

| Deck size | Matches | Mean rounds | Ember wins | Tide wins | Hollow wins | Ironwood wins |
|---:|---:|---:|---:|---:|---:|---:|
| 20 | 768 | 12.95 | 60.4% | 49.5% | 60.9% | 52.6% |
| 25 | 768 | 14.76 | 63.0% | 57.3% | 54.2% | 57.3% |
| 30 | 768 | 16.53 | 46.4% | 65.1% | 56.8% | 37.0% |

All 2,304 matches completed with no card-conservation violations. A first large sample found Ironwood at 33.9% in the 30-card format; assigning Harmony to Verdigris Boar and Relay to Briar Lantern, with more emphasis on Ironwood synergy pieces in rival deck selection, raised the result to 37.0%. The 25-card sample improved from 52.6% to 57.3%. The 30-card Tide/Ironwood disparity still needs human playtesting and potentially targeted changes; do not interpret a single scripted deck per faction as a definitive balance verdict. The 20–25-card format is a reasonable starting recommendation.

## Database and verification

V13 expands the artwork and tactic constraints and adds the sixteen support records. V14 stores previous default stats in `arena_balance_v5_backup` and updates only matching, unmodified active cards. Existing ownership, decks and original card identities remain intact. The test suite covers individual new support effects, formation requirements, shared limits, hidden trap timing, undo, catalogue filters, booster availability, mixed deck persistence, and the artwork resources. PostgreSQL tests use an isolated test database; existing player data is never changed by test runs.

Final verification: Java compilation targeting Java 21, all 14 Flyway migrations applied on a fresh PostgreSQL test database, and all 94 JUnit tests passed (0 failures, 0 skipped), including the stable-identity/custom-stats regression test. The local test launcher used the cached Maven dependencies without downloading any new libraries.
