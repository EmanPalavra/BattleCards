# BattleCards — Effect System 7.0

## Design and research

The official [Yu-Gi-Oh! card database](https://www.db.yugioh-card.com/yugiohdb/external/card_search.action), [official rulebook](https://img.yugioh-card.com/eu/wp-content/uploads/2022/07/Rulebook_v9_en.pdf), [card text explanation](https://www.yugioh-card.com/en/play/psct/psct-3/) and representative [Duel Links card listings and deck usage](https://www.duellinksmeta.com/cards) inform the design. The point is readable conditions, costs, targets, effect windows, limits and deck synergy, not copying existing card identities, text, artwork or the entire rule system. The external database was sampled across card types and mechanics, not exhaustively scraped.

BattleCards uses the term **Level**, not Rank, for its ordinary monsters. Levels 1–4 use a Normal Summon without a Tribute; 5–6 require one Tribute; 7–8 require two. Level is derived from stable design identity, independent of display name and artwork edits. The older Quick Clash rules remain separate. All 70 active monsters and 24 support cards have revised explanations, and the card inspector contains the full rule. 

## Effect timing

| Category | Resolution |
|---|---|
| Continuous Effect | Applies while its conditions are true. |
| Trigger Effect | Resolves automatically after the specified event, subject to its shared or individual allowance. |
| Battle Effect | Applies in the relevant attack calculation. |
| Ignition Effect | Player chooses when to use it in Deployment; choose a legal target, pay HP and exhaust its source for the turn. |
| Summoning Effect | Provides a Special Summon route, respecting the shared limit. |
| Normal Spell | Resolve during Deployment, then send to the Graveyard. |
| Continuous Spell | Remains face-up until its specified battle or attack; occupies a support zone. |
| Normal Trap | Set face-down; automatic response if armed and the specified condition is met. |
| Counter Trap | Responds to a specified removal effect within its supported reaction window. |

BattleCards deliberately does not implement a full multi-link Chain, Quick Effects, Flip Effects or an Extra Deck. Its reaction windows resolve immediately and the first eligible armed battle Trap, in zone order, is selected. This avoids misleading subtype labels. HP remains the game's existing health resource.

## New monster effects

| Effect | Trigger / cost | Outcome |
|---|---|---|
| Fortify | Deployment, 250 HP, another allied Defense Position monster | Target gains the card's DEF bonus until its next resolved battle. |
| Scour | Deployment, 350 HP, matching-element ally, occupied opposing Spell/Trap Zone | Destroy the card in the chosen zone; hidden identity is not exposed in the target picker. |
| Pin | Deployment, 300 HP, opposing Attack Position monster within the stated Level limit | Change it to Defense Position. |
| Hex | Deployment, 300 HP, opposing Effect Monster within the stated Level limit | Negate its monster effect until its next resolved battle ends. |
| Focus | Deployment, 400 HP, matching-element ally, available bonus-draw allowance | Draw one card. |
| Offering | Used as a Tribute for a Tribute Summon | Draw one card using the shared bonus-draw allowance. |

Ignition Effects require a ready source, consume its attack/position-change opportunity for that turn, and cannot be repeated across monsters sharing the same effect that turn. A cost that would deplete HP is not legal. A rejected effect does not change the match revision or state. A resolved activated effect is irreversible.

The six effect identifiers are assigned to ten existing designs: Brass Salamander and Copper Badger (Fortify), Salt Finch and Briar Lantern (Offering), Brine Seer (Focus), Drowned Librarian (Pin), Chalk Skitter and Mirror Warden (Hex), Crypt Locksmith and Caldera Astronomer (Scour).

## Spell and Trap strategy

- Current Compass searches a chosen eligible monster from the Deck. The list is sorted by identity rather than revealed deck order.
- Grave Lantern and Thorn Rebirth let the player select eligible monsters in their own Graveyard. Conditional revival and shared limits remain in force.
- Ashen Ambush now destroys an eligible surviving attacker after it destroys a small monster in battle, rather than serving as a second stat penalty.
- Crypt Reversal prevents eligible monster destruction instead of adding more ATK/DEF. Its protection does not remove the battle damage.
- Existing attack interruption, bounce, support destruction, reactive damage, piercing, recovery and protection effects retain their distinct roles. Normal Spells are once per identity per turn; support cards have no element attribute.
- V17 refreshes the stored descriptions of all 24 support cards by immutable tactic identity. Existing historical migrations are unchanged. Card IDs, ownership and saved-deck references are unchanged.

## User interface

The card-face Level badge contains a numeric value and a row of gold compass pips. Small cards prioritize the numeric value over the pips. The field also displays a numeric Level alongside the battle position, and Deck Builder filters by summoning tier. Card inspection shows the effect timing category, Level and complete explanation. An available Ignition Effect has an Effect button in its monster zone. Its target dialog explains the HP price and effect before submitting.

The authoritative live catalogue and rules are `monster-balance.txt`, `MonsterDesign.java`, `ArenaTactic.java`, and `ArenaMatch.java`. The [complete v7 effect catalogue](effect-catalogue-v7.md) lists all 94 active cards with their current Levels, stats and full rules. See the historical [v6 catalogue](tactical-duel-v6.md) for the previous balance snapshot.

## Validation

- 116/116 JUnit tests passed, including PostgreSQL integration on a freshly created isolated database. Nine additional tests exercise selectable targets, legal activation, HP costs, timing, Tribute draws, card conservation and the new Trap behavior.
- Browser smoke test on the isolated test application: the 94-card catalogue rendered, numeric Level and gold pips were visible on multiple Level 5–8 designs, the card face provided a Read effect control, and Caldera Astronomer's complete Ignition Effect was visible next to the enlarged card without scrolling at approximately 1265×712. In-arena effect resolution and validation were exercised through the server-side tests.
- 2,304 deterministic simulated duels across 20, 25 and 30-card decks terminated without invalid state or missing cards. These are a scripted player versus the HARD AI; they are not measured live-player PvP rates.

| Deck size | Ember win rate | Tide win rate | Hollow win rate | Ironwood win rate | Mean rounds |
|---:|---:|---:|---:|---:|---:|
| 20 | 58.9% | 70.3% | 46.4% | 45.3% | 8.20 |
| 25 | 62.0% | 62.5% | 44.3% | 44.3% | 8.80 |
| 30 | 57.8% | 56.8% | 50.0% | 62.5% | 8.88 |

The new interaction system is functionally validated, but those results still indicate a Tide advantage in small decks and comparatively weaker Hollow/Ironwood performance in some formats. Human playtesting and further metagame tuning are required before claiming competitive balance.
