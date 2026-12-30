# Full decks and tactical Skirmish

## Design reference

Konami's official [Speed Duel tutorial](https://www.yugioh-card.com/eu/play/speed-duel-tutorials/speed-duel-tutorial-part-1/) demonstrates a 20-30-card main deck, a four-card opening hand, three monster zones, three support zones and a three-copy ceiling. Its [Speed Duel guide](https://img.yugioh-card.com/eu/wp-content/uploads/2022/07/Speed_Duel_Guide_EN.pdf) explains situational Spell/Trap timing. [Duel Links structure decks](https://www.konami.com/yugioh/duel_links/en/box/sd-legendary_warriors/) provide examples of cards designed to work with complementary effects.

BattleCards retains its own energy, 6000 HP, original card identities, battlefield rules and automatic trap resolution. It does not implement Yu-Gi-Oh's exact chain, Extra Deck, skills or summoning system.

## Deck sizes and composition

- Compact: 6-19 cards, preserving older saved decks. Full: 20-30 cards.
- Maximum three owned copies per design, minimum half monsters (rounded up), never fewer than four monsters in a ready deck. Incomplete drafts are allowed.
- Recommend approximately 65-75% monsters, 25-35% support. For 30 cards: 21 monsters, 5 Magic, 4 Trap. For 20: 14 monsters, 3 Magic, 3 Trap.
- The deck editor calculates the probability of at least one 1-2-energy monster among four opening cards, the energy curve, composition and affinity.
- Rival deck size matches the player; it selects a mixture of low/mid/high energy monsters and both kinds of support, capped at three copies. The second side draws on the first turn in full-format matches.

## Decisions and counterplay

- Opening redraw: once before the first successful action. Exchange: discard and redraw a selected card for 1 energy once per turn. Both reveal new information and cannot be undone.
- Arm/Hold: choose whether your set trap reacts; an opponent sees only the card back. Arming/holding is reversible with Undo until another irreversible action resolves.
- Ember Pulse: target the rival core or an occupied opposing support zone. Targeted removal reveals the destroyed support only on resolution.
- Shell Courier: Search for the first eligible matching low-level monster in the deck with a matching ally. Shares the bonus-draw limit with Channel and enhanced Tidal Insight.
- Barrow Harpist: Salvage the latest matching-element support from discard on destruction; shares Reclaim's once-per-round limit.
- Recall requires 1 additional energy and enemy hand capacity; Tide's high-level Recall is capped at Lv 4. Hunter's bonus is capped at 500. Tidal Insight can be used once per turn, and its enhanced second draw costs one extra energy and consumes the shared bonus-draw limit.
- V10 and V11 migrate original support descriptions. V12 changes 12 original monster stat pairs with a per-card backup and only where the old stats match the prior defaults; administrator customizations and retired cards are excluded.
- Combat decisions, timing, legality, hidden information and effects are checked server-side. See ArenaTacticsExpansionTest and the full-deck PostgreSQL integration test.

## Simulation results

The diagnostic simulator used a scripted player against production HARD AI with four faction-oriented decks, 12 seeds per matchup, and each of 20, 25 and 30 cards. These are not actual human win rates.

| Deck size | Games | Avg rounds | Ember wins | Tide wins | Hollow wins | Ironwood wins |
|---|---:|---:|---:|---:|---:|---:|
| 20 | 192 | 14.77 | 52.1% | 54.2% | 68.8% | 58.3% |
| 25 | 192 | 15.28 | 60.4% | 52.1% | 39.6% | 47.9% |
| 30 | 192 | 16.51 | 39.6% | 68.8% | 64.6% | 56.3% |

All **576** matches completed. Tide's previously observed 83.3% win rate in both 20- and 30-card samples was reduced to 54.2% and 68.8%. The 30-card Tide/Hollow advantage and the 25-card Hollow weakness warrant further human playtesting; these results are not a claim of perfect balance.
