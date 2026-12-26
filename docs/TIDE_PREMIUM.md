# Tide artwork and combat refinement

[Six before-and-after comparisons](TIDE_PREMIUM_PRIJE_POSLIJE.webp) · [All 18 cards in the game renderer](TIDE_PREMIUM_KARTICE.webp) · [Verified pre-refinement backup](TIDE_PREMIUM_BACKUP.zip)

## Artwork

The built-in ImageGen tool edited six BattleCards illustrations individually, using the existing Tide asset for identity and an Ember asset for line and shadow reference. The six replacements use their existing 1024 × 1024 WebP paths. The renderer supplies foil and other rarity treatments. [ImageGen prompts](TIDE_IMAGE_PROMPTS.md#premium-refinement)

| Illustration | Final ImageGen direction and selection |
|---|---|
| [Floodgate Sentry](../src/main/resources/static/images/cards/bc-71.webp) | Retain the navy and brass lock guardian. Use a low three-quarter view, keyed pincers, a visible sluice wheel, angular plates, and discrete piston joints. Draw the distant floodgate and foam with broader shapes. |
| [Squall Manta](../src/main/resources/static/images/cards/bc-32.webp) | Keep the ray's paired head lobes and one whip tail. Give the banking silhouette angular fins, silver and seafoam storm marks, and an expressive brow. Limit the lightning to one distant stroke. |
| [Salt Finch](../src/main/resources/static/images/cards/bc-23.webp) | Keep the small coastal bird and chalk cliffs. Build the crest from three sweeping plumes, show both articulated wings, and separate the two geometric tail feathers. Use the scalloped wing markings to echo sea foam. |
| [Reed Lurker](../src/main/resources/static/images/cards/bc-22.webp) | Preserve the mauve ambush predator at water level. Clarify the wedge-shaped head, amber eye, layered reed armor, forelimb connection and weight on the toes. Use broad camouflage markings in place of repeated reptile texture. |
| [Silt Scout](../src/main/resources/static/images/cards/bc-25.webp) | Keep the existing scout, outfit, rope, tattoo and driftwood. Ground the crouch with a planted front foot, tucked rear leg and a clearly braced forearm and hand. Preserve the rose saltmarsh at dusk. |
| [Riptide Stag](../src/main/resources/static/images/cards/bc-28.webp) | Retain the three teal spirals, paired golden antlers and leftward leap. Clarify the four hooves and hock lines and give the rear hooves a single arc of water. |

The full-resolution review also covered Shell Courier, Foam Sprite, Canal Toad, Pearl Watcher, Kelp Bladesmith, Brine Seer, Drowned Librarian, Abalone Colossus, Glasswake Leviathan, Moonwell Sovereign, Glassfin Runner and Starfall Nautilus. All 12 match the backup byte for byte. The [previous reconstruction](TIDE_ARTWORK.md) documents the earlier art pass.

## Balance methodology

Skirmish commits three distinct active cards from the player's collection, in order, at a combined level cost of at most 11. A level-six card leaves five points for both teammates. Strike adds 100 ATK and removes 100 DEF. Guard removes 150 ATK and adds 200 DEF. Balanced uses printed stats. Both sides deal max(0, their ATK minus the opposing DEF) simultaneously. The larger damage wins the round, equal damage draws, and a match is decided by round wins. A score margin is useful for diagnosis even in a match decided by one round.

When both sides deal positive damage, round margin is the difference between the two ATK + DEF totals after modifiers. A DEF bonus can otherwise stop dealing value once incoming damage reaches zero, and it can turn a loss into a draw without creating a win. An ATK bonus or opponent DEF reduction only scores after the attack crosses the defender's threshold. Curse reduces the opposing ATK and follows the defensive threshold. Simultaneous effects read the selected stances and previous result, and effective stats have a floor of zero. There is no elemental damage multiplier. Root checks the previous card's element, Kinship checks creature type, Pursuit and Vengeance read the previous result, and Rally can add ATK to the immediate same-element successor after a loss. Flow selects one branch. Every bonus or reduction lasts the affected round.

The budget starts with the observed printed distribution, then considers role, level cost, stance and sequence restrictions, and the expected boost. Estimate each branch as magnitude × its own observed trigger rate, then replay the same round with the effect disabled to measure the result. For example, Brine Seer's +400 DEF and +400 ATK are alternatives. A 73.85% combined trigger rate represents about 295 raw conditional points per appearance before damage thresholds. It raised round wins by 11.24 percentage points. Floodgate's +350 DEF triggered 37.03% of the time and changed wins by 0.07 points while preventing 1.25 points of losses. Rarity is outside the power budget.

| Level | Active cards | Proposed budget | Prior ATK + DEF min / mean / max | Final min / mean / max |
|---|---:|---:|---:|---:|
| 1 | 6 | 900–1500 | 950 / 1173 / 1330 | 950 / 1173 / 1330 |
| 2 | 21 | 1300–2100 | 1350 / 1796 / 2200 | 1350 / 1802 / 2200 |
| 3 | 16 | 2000–2800 | 2050 / 2493 / 2870 | 2050 / 2494 / 2870 |
| 4 | 12 | 2600–3400 | 2800 / 3142 / 3460 | 2800 / 3138 / 3460 |
| 5 | 10 | 3200–4000 | 3450 / 3800 / 4050 | 3450 / 3805 / 4050 |
| 6 | 5 | 3700–4500 | 4000 / 4236 / 4530 | 4000 / 4214 / 4530 |

These envelopes guide role selection. They overlap and tolerate specialized outliers. A heavy defender can spend most of its value on preventing losses. Standard attackers spend more on useful damage thresholds, and high-cost monsters must justify taking deployment points from their teammates.

Historical TCG examples illustrate separate trade-offs. Penguin Soldier combines low printed stats with conditional interaction, Aqua Madoor uses its budget for defense, and Mother Grizzly accepts modest stats in exchange for a conditional follow-up. [Penguin Soldier](https://www.db.yugioh-card.com/yugiohdb/card_search.action?cid=4608&ope=2&request_locale=en), [Aqua Madoor](https://www.db.yugioh-card.com/yugiohdb/card_search.action?cid=4219&ope=2&request_locale=en), [Mother Grizzly](https://www.db.yugioh-card.com/yugiohdb/card_search.action?cid=4926&ope=2&request_locale=en).

Gagagigo and Giga Gagagigo show two budgets for straightforward attackers at different levels. Levia-Dragon couples a higher level with a specific prerequisite for its effect. These examples informed the trade-offs between cost, stats and reliability. The numerical budgets and abilities here are BattleCards designs. [Gagagigo](https://www.db.yugioh-card.com/yugiohdb/card_search.action?cid=5759&ope=2&request_locale=en), [Giga Gagagigo](https://www.db.yugioh-card.com/yugiohdb/card_search.action?cid=5871&ope=2&request_locale=en), [Levia-Dragon – Daedalus](https://www.db.yugioh-card.com/yugiohdb/card_search.action?cid=5895&ope=2&request_locale=en).

## Tide card data

All 18 cards keep their existing levels, creature types, rarity and IDs. Six are Standard Monsters. Prior values are the inventory immediately before this refinement.

| Card | Lv | Role | Prior ATK / DEF | Final ATK / DEF | Prior effect | Final effect |
|---|---:|---|---:|---:|---|---|
| Shell Courier | 2 | Flexible support | 610 / 1260 | 600 / 1250 | Flow 260 | Flow 250 |
| Reed Lurker | 2 | Defensive creature | 880 / 1040 | 800 / 1200 | Standard | Standard |
| Salt Finch | 2 | Low-cost attacker | 940 / 670 | 950 / 650 | Standard | Standard |
| Foam Sprite | 1 | Same-element follow-up support | 250 / 900 | 200 / 950 | Undertow 490 | Rally 350 |
| Silt Scout | 2 | Guard disruptor | 770 / 1160 | 850 / 1150 | Expose 280 | Expose 350 |
| Canal Toad | 2 | Defensive wall | 470 / 1480 | 400 / 1500 | Standard | Standard |
| Pearl Watcher | 3 | Defensive formation specialist | 850 / 1620 | 800 / 1650 | Undertow 460 | Root 400 |
| Riptide Stag | 3 | Balanced comeback fighter | 1280 / 1250 | 1300 / 1200 | Flow 320 | Vengeance 350 |
| Kelp Bladesmith | 3 | Standard warrior attacker | 1470 / 890 | 1650 / 850 | Standard | Standard |
| Brine Seer | 3 | Tactical stance support | 1060 / 1450 | 1000 / 1450 | Flow 390 | Flow 400 |
| Drowned Librarian | 4 | Disruptor against peers and bosses | 1340 / 1780 | 1300 / 1750 | Curse 410 | Curse 400 |
| Squall Manta | 4 | Anti-Guard attacker | 1740 / 1200 | 1800 / 1200 | Expose 430 | Expose 400 |
| Abalone Colossus | 5 | Heavy Standard defender | 1610 / 2290 | 1500 / 2500 | Standard | Standard |
| Glasswake Leviathan | 6 | Offensive boss | 2320 / 1740 | 2400 / 1700 | Flow 510 | Expose 500 |
| Moonwell Sovereign | 5 | Stance-controlled guardian | 1730 / 2120 | 1700 / 2100 | Undertow 620 | Ward 500 |
| Glassfin Runner | 2 | Fast Standard attacker | 970 / 580 | 1100 / 500 | Standard | Standard |
| Floodgate Sentry | 4 | Reactive construct | 1260 / 2070 | 1200 / 2100 | Undertow 370 | Undertow 350 |
| Starfall Nautilus | 6 | Adaptable boss | 2160 / 2340 | 2100 / 2250 | Flow 470 | Flow 450 |

The initial trial used the supplied targets for every printed stat. With that trial's effects, Tide won 22.80% against Ironwood and 29.13% against Hollow. The final configuration recovered most of that gap through the following stat adjustments.

- **Early support.** Shell Courier +50 DEF keeps its response useful at level 2. Foam Sprite +100 DEF gives it a viable stall option with its new Rally. Pearl Watcher +100 ATK keeps one route to damage as Root replaces the broader anti-Strike defense.
- **Low-cost choices.** Reed Lurker +50 ATK and +50 DEF gives a more credible defensive alternative. Silt Scout +50 ATK and +50 DEF helps it convert Expose into useful damage and survive while disrupting. Glassfin Runner +100 ATK widens its edge over Salt Finch against low-ATK cards with moderate DEF.
- **Anti-Guard pressure.** Kelp Bladesmith +50 ATK gives a Standard answer to the opening Briar Lantern. Squall Manta +50 ATK and +100 DEF trades some Expose magnitude for enough base power to engage mid-level monsters. Glasswake Leviathan +50 DEF compensates for losing the defensive branch of Flow.
- **Mid-level defenders.** Drowned Librarian +50 DEF preserves one defensive breakpoint against peers. Floodgate Sentry +50 ATK and +50 DEF keeps it distinct from the level-five Colossus, while its reduced Undertow only helps against Strike.

## Simulation

[The simulator](../tools/TideBalanceSimulation.java) calls the production Skirmish resolver. It samples 10,000 legal three-card matches per row with a fixed seed and identical draws and stances before and after the change. Uniform stance selection is used unless a stance is named. The mixed row uses a Tide opener and two non-Tide allies against the pooled rival cards. Each version also runs 11,340 first-round pairings across the 18 Tide cards, all 70 active cards and all nine stance combinations. These samples estimate behavior under the stated selection policies.

Run it from the project root after a Maven test run. For the prior version, prepend the extracted backup directory to the Java classpath so its `monster-balance.txt` takes precedence.

```powershell
$report = [xml](Get-Content -Raw target/surefire-reports/TEST-ba.unze.battlecards.BoosterDrawTest.xml)
$classPath = ($report.testsuite.properties.property | Where-Object Name -EQ 'java.class.path').value
java -cp $classPath tools/TideBalanceSimulation.java
```

| Tide strategy or opponent | Prior win / draw / loss | Final win / draw / loss | Prior → final mean damage margin per match |
|---|---:|---:|---:|
| Ember | 41.63 / 30.75 / 27.62% | 40.77 / 31.67 / 27.56% | +97.5 → +101.9 |
| Hollow | 32.25 / 33.52 / 34.23% | 32.25 / 33.40 / 34.35% | −24.3 → −17.5 |
| Ironwood | 24.71 / 36.91 / 38.38% | 24.39 / 36.81 / 38.80% | −102.7 → −107.3 |
| Tide Strike vs pooled Guard | 35.81 / 32.38 / 31.81% | 34.65 / 34.04 / 31.31% | +86.2 → +97.0 |
| Tide Guard vs pooled Strike | 37.62 / 35.20 / 27.18% | 35.97 / 35.16 / 28.87% | +33.1 → +3.2 |
| Tide Common/Rare vs Super Rare+ | 0.25 / 5.19 / 94.56% | 0.63 / 7.45 / 91.92% | −750.5 → −777.7 |
| Tide Super Rare+ vs Common/Rare | 90.59 / 8.45 / 0.96% | 89.81 / 9.30 / 0.89% | +784.5 → +742.2 |
| Mixed Tide-led side | 34.21 / 32.72 / 33.07% | 33.59 / 32.82 / 33.59% | −1.2 → −7.9 |

The rarity-only deck samples favor higher-level cards because the pools have different level distributions and the cap is a maximum. The equal-level Common/Rare Tide openers won 15.56%, drew 66.67% and lost 17.78% against Super Rare+ from 90 stance pairings. The prior sample was 5.56% wins, 63.33% draws and 31.11% losses. Against peers, Silt Scout won 32.78% and drew 67.22% of openers. Canal Toad drew 96.11% of its openers. Glassfin Runner and Salt Finch each won 11.11% of equal-level openers and work best against targets with low attack or a vulnerable defense threshold. Foam Sprite's value comes from setup and draws. It won zero sampled rounds on its own. Starfall won 72.22% of its 36 non-mirror, equal-level openers. Its mean margin in those openers fell from +352.5 to +310.0, and its six-point cost leaves five points for both teammates.

Ironwood retains its advantage in random lineups. A targeted level-ten team of Kelp Bladesmith in Strike, Silt Scout in Guard and Abalone Colossus in Guard defeats the game's level-eleven Ironwood lineup by winning the opener and drawing the next two rounds.

| Final round stratum | Rounds | Win | Draw | Loss | Mean margin |
|---|---:|---:|---:|---:|---:|
| Strike / Strike | 19,916 | 37.87% | 24.95% | 37.18% | −6.4 |
| Strike / Balanced | 20,141 | 33.99% | 29.92% | 36.09% | −16.0 |
| Strike / Guard | 50,099 | 30.18% | 40.56% | 29.26% | +25.8 |
| Balanced / Strike | 20,051 | 35.04% | 29.77% | 35.20% | −10.9 |
| Balanced / Balanced | 20,029 | 29.81% | 37.55% | 32.64% | −19.1 |
| Balanced / Guard | 19,805 | 25.91% | 47.12% | 26.96% | +16.5 |
| Guard / Strike | 49,977 | 29.99% | 42.04% | 27.97% | −4.0 |
| Guard / Balanced | 19,852 | 25.58% | 48.02% | 26.40% | −16.8 |
| Guard / Guard | 20,130 | 22.55% | 57.48% | 19.98% | +15.0 |
| Equal level | 50,573 | 21.37% | 63.12% | 15.51% | +24.7 |
| Different levels | 189,427 | 32.43% | 33.96% | 33.61% | −4.8 |

The next table compares each effect against a replay of the affected round with only that card's effect disabled. Percentages use all appearances, including non-activations. For Rally, the affected round belongs to the recipient and appearances in the final slot count as non-activations.

| Card | Trigger and best-case stat shift | Activated | Wins gained | Losses prevented | Mean margin gain |
|---|---|---:|---:|---:|---:|
| Shell Courier | Foe Strike +250 DEF, foe Guard +250 ATK | 75.99% | +1.98 pp | +5.58 pp | +37.3 |
| Foam Sprite | After losing, next Tide ally +350 ATK | 36.35% | +5.26 pp | +1.37 pp | +55.4 |
| Silt Scout | Foe in Guard −350 DEF | 38.42% | +5.10 pp | +1.31 pp | +22.1 |
| Pearl Watcher | Follows Tide, +400 DEF | 64.50% | +0.96 pp | +7.56 pp | +25.5 |
| Riptide Stag | Previous ally lost, +350 ATK | 23.89% | +4.43 pp | +0.97 pp | +38.4 |
| Brine Seer | Foe Strike +400 DEF, foe Guard +400 ATK | 73.85% | +11.24 pp | +5.36 pp | +79.0 |
| Drowned Librarian | Foe of equal or higher level −400 ATK | 21.89% | +1.03 pp | +5.78 pp | +26.6 |
| Squall Manta | Foe in Guard −400 DEF | 37.34% | +5.71 pp | +1.94 pp | +124.0 |
| Glasswake Leviathan | Foe in Guard −500 DEF | 38.79% | +4.30 pp | +1.59 pp | +183.8 |
| Moonwell Sovereign | In Guard, +500 DEF | 39.69% | +0.58 pp | +0.81 pp | +2.7 |
| Floodgate Sentry | Foe in Strike, +350 DEF | 37.03% | +0.07 pp | +1.25 pp | +3.2 |
| Starfall Nautilus | Foe Strike +450 DEF, foe Guard +450 ATK | 78.01% | +5.73 pp | +0.17 pp | +155.3 |

The effects can contribute zero margin even when triggered if the relevant damage is already blocked. Placing Foam Sprite before Riptide Stag can legitimately give the Stag +700 ATK after a Tide loss, with one bonus from each ability. Guard supplies an independent stance modifier to Moonwell's Ward. Flow never supplies both of its bonuses in one round.

## Existing saves and recovery

On startup, the transaction updates active Tide cards with the canonical artwork index and name if their stored ATK and DEF still match the original balance migration. The database keeps the removed values in `tide_balance_v2_backup` and preserves collection references. A later admin override remains in place. Fresh installs seed the refined values. All other elemental data rows and the Skirmish, booster, rarity and currency rules retain their existing definitions.

To restore a migrated database alongside the previous application data, run this guarded update. The backup archive contains the previous `monster-balance.txt` and all 18 prior Tide images.

```sql
BEGIN;
UPDATE cards AS card
SET attack = backup.old_attack, defense = backup.old_defense
FROM tide_balance_v2_backup AS backup
WHERE card.id = backup.card_id
  AND card.name = backup.card_name AND card.art_index = backup.art_index
  AND (card.attack, card.defense) = (backup.new_attack, backup.new_defense);
COMMIT;
```

## Application verification

All 24 Maven tests passed with an isolated PostgreSQL database. The migration tests cover an existing save, a legacy Water alias, custom stats, retired cards, repeat execution and fresh Tide seeds. Combat tests cover stance counters, Rally into Vengeance, formation defense and the level-ten Ironwood matchup. The booster distribution tests ran with the application's standard weights.

In the rendered collection, all 18 active Tide cards matched the database values and rarity classes, decoded at 1024 × 1024, and opened in the inspection dialog. The desktop comparison sheet fit every card description after enabling the existing compact effect wording for Tide. Mobile inspection retained the frame and readable rules. A separate browser run purchased and opened Tide Archive, verified the printed stats and live Astral effect, and found the opening in history. The browser used a guaranteed Astral slot in the isolated test application so the rarity presentation could be exercised deterministically.
