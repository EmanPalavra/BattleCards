# Ember final polish

[All 18 cards as rendered by the application](EMBER_KARTICE.webp) · [Three artwork comparisons](EMBER_POLISH_PRIJE_POSLIJE.webp)

## Artwork

The built-in ImageGen tool used the previous BattleCards artwork as the edit target. The approved images remain square at 1024 × 1024 pixels, with the original filenames and card artwork indices.

| Illustration | Final edit direction used in ImageGen |
|---|---|
| [Caldera Astronomer](../src/main/resources/static/images/cards/bc-74.webp) | Reframe to a tighter, low-angle waist-up view. Keep the silver-haired astronomer, dark ultramarine robe, cinnabar scarf and armillary. Make the face, grip and three connected rings readable and leave a small band of volcanic horizon. |
| [Furnace Seraph](../src/main/resources/static/images/cards/bc-19.webp) | Keep the diving pose, red hair, white-bronze armor, flame-feather wings, sword and blue sky. Clarify the foreshortened near gauntlet and the far sword grip with restrained highlights. |
| [Ashglass Oracle](../src/main/resources/static/images/cards/bc-17.webp) | Keep the seated portrait, black-red hood, ember, blue glass and brass tripod. Clarify the hand bracing the glass, sharpen the face and simplify the glass into a few distinct planes. |

The reviewed illustrations retained from the approved pass are Lantern Imp, Ash Hound, Cinder Moth, Furnace Rat, Sootbound Squire, Hearth Wisp, Kiln Jackal, Brass Salamander, Coalwing Harrier, Ember Duelist, Magma Tortoise, Crownforge Giant, Sunvault Wyrm, Kiln Tinker and Cinder Bison.

## Combat

| Card | Prior ATK / DEF | Refined ATK / DEF | Role in Skirmish |
|---|---:|---:|---|
| Lantern Imp | 280 / 620 | 300 / 650 | On a loss, grants **+300 ATK** to the next Ember ally. |
| Ash Hound | 960 / 410 | 950 / 400 | Gains **300 ATK** after an allied win. |
| Cinder Moth | 330 / 790 | 350 / 800 | Gains **250 DEF** against Strike. |
| Furnace Rat | 990 / 380 | 1100 / 450 | Standard attacker, with **1100 ATK** at level 2. |
| Sootbound Squire | 680 / 1410 | 750 / 1450 | Gains **300 DEF** in Guard. |
| Hearth Wisp | 430 / 1180 | 550 / 1200 | Gains **350 DEF** following another Ember monster. |
| Kiln Jackal | 1430 / 690 | 1500 / 750 | Gains **350 ATK** after an allied loss. |
| Brass Salamander | 870 / 1710 | 850 / 1700 | Gains **400 DEF** following a Construct. |
| Coalwing Harrier | 1490 / 540 | 1500 / 550 | In Strike, gains **400 ATK** and loses **200 DEF** in addition to the stance modifiers. |
| Ember Duelist | 1760 / 1180 | 1800 / 1250 | An opponent in Guard loses **350 DEF**. |
| Magma Tortoise | 1110 / 2100 | 1150 / 2100 | Gains **350 DEF** against Strike. |
| Ashglass Oracle | 1370 / 1570 | 1400 / 1650 | An equal- or higher-level opponent loses **400 ATK**. |
| Crownforge Giant | 1840 / 2280 | 1800 / 2250 | Gains **350 DEF** against Strike or **350 ATK** against Guard. |
| Furnace Seraph | 2290 / 1240 | 2250 / 1250 | Gains **400 ATK** after an allied win. |
| Sunvault Wyrm | 2500 / 1510 | 2450 / 1550 | In Strike, gains **450 ATK** and loses **200 DEF** in addition to the stance modifiers. |
| Kiln Tinker | 700 / 930 | 750 / 1100 | Gains **350 DEF** following a Warrior. |
| Cinder Bison | 1840 / 870 | 1950 / 850 | Standard bruiser, with **1950 ATK** and **850 DEF** at level 4. |
| Caldera Astronomer | 1920 / 1510 | 1950 / 1500 | An opponent in Guard loses **500 DEF**. |

Brass Salamander is a Construct for the existing Kinship effect. Its printed Construct frame is preserved. Construct allies in other elements can now trigger its defensive bonus. The combat engine, deployment costs and draw rules are the existing BattleCards rules.

The refinement updates matching Ember cards still at their version-one stats. A transaction archives their replaced values in `ember_balance_v2_backup` and keeps collection references intact. A fresh install seeds the refined values directly. Existing custom ATK and DEF values are preserved.

## Readability

Ember uses concise wording for the existing round rules. The text area has more room at the same card dimensions. In narrow cards, **Read effect** or **Read description** opens the existing inspection dialog and shows the complete text. The frame, typeface and foil treatments are shared with the approved template.

## Verification

The application was checked with an isolated PostgreSQL database. All 18 Ember cards were reviewed in a real collection and in the inspection dialog at desktop and mobile widths. Tests cover printed stats, stance reactions, previous-round triggers, Construct and Warrior synergy, migration, repeat startup and custom stats. A foil check used the in-app Astral card inspection.

The same seeded set of 10,000 random valid same-element lineups per opponent was played with each balance table in the actual Skirmish engine. This sample measures untuned lineups. Separate tests cover deliberately selected Ember lineups against the three in-game rival elements.

| Opponent | Prior wins / draws / losses | Refined wins / draws / losses |
|---|---:|---:|
| Tide | 2602 / 2818 / 4580 | 2815 / 3064 / 4121 |
| Hollow | 2488 / 2774 / 4738 | 2841 / 2966 / 4193 |
| Ironwood | 2015 / 3090 / 4895 | 2343 / 3203 / 4454 |
