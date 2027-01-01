# First Major Expansion (FE-II)

40 new active monsters, ten per element, with stable design/artwork identifiers 100–139. The migration inserts only missing designs, extends the database constraints, and preserves existing card and ownership rows. The active catalogue expands from 70 to 110 monsters, plus the existing 24 support cards.

## Distribution

| Element | Common | Rare | Super Rare | Ultra Rare | Secret Rare | Ultimate Rare |
|---|---:|---:|---:|---:|---:|---:|
| Ember | 4 | 2 | 2 | 1 | 1 | 0 |
| Ironwood | 4 | 2 | 2 | 1 | 1 | 0 |
| Hollow | 4 | 2 | 2 | 1 | 1 | 0 |
| Tide | 4 | 2 | 2 | 1 | 0 | 1 |

The 40 independent illustrations were visually reviewed by element, including eight benchmark cards rendered using the actual card template before the remaining artwork was generated. Each illustration is a unique 1024 × 1024 WebP; total encoded size is 10,450,554 bytes (about 10.45 MB, 261 KB/card). Existing frames, rarity rendering and prior artwork are not changed by this expansion. See the [gallery](MAJOR_EXPANSION_GALLERY.html) and [artwork briefs](MAJOR_EXPANSION_ART_BRIEFS.md).

## Combat

The new set reuses existing bounded tribute, recovery, special-summon, bonus-draw, negation and control mechanisms. Eight new tactical mechanisms cover actual position changes, their exploitation, battle retaliation with matching allies, graveyard synergy, effect-monster hunting, exploiting temporary weakness, positional defense, and actual Tribute Summon synergy. They participate in shared combat previews, resolution, AI scoring and undo where applicable. Graveglass Mantis ATK was adjusted from 1750 to 1650, and Trenchwake Kraken DEF from 2350 to 2200 to compensate for their effects. Existing cards' stats were not changed. Full effects are in tactical Skirmish; the legacy Quick Clash engine retains only its supported subset of effects.

## Pull probabilities

Five-card boosters retain four Common slots and one premium slot. Its rarity odds remain Rare 70%, Super Rare 17%, Ultra Rare 8%, Secret Rare 3%, Ultimate Rare 1.65%, Astral Rare 0.35%. Only individual card weights within each selected tier are affected. New cards receive 4 tickets in home and matching thematic packs, except Secret Rare (2) and Ultimate Rare (1), to reduce dilution. Existing weights, pack prices and rewards are unchanged. No new Astral Rare card is added.

| Pack | Eligible before → after | Featured chance before → after | Relative change |
|---|---:|---:|---:|
| Ember Court | 63 → 73 | 0.2625% → 0.2625% | 0% |
| Tide Archive | 63 → 73 | 0.2100% → 0.2100% | 0% |
| Hollow Vault | 62 → 72 | 1.2375% → 1.2375% | 0% |
| Ironwood March | 61 → 71 | 3.0000% → 2.5714% | -14.29% |
| Wrath of the Ancients | 66 → 75 | 1.5000% → 1.3846% | -7.69% |
| Beyond the Astral Veil | 67 → 71 | 0.1500% → 0.1500% | 0% |
| Throne of the Fallen | 65 → 71 | 2.2500% → 2.0000% | -11.11% |

| New chase card | Chance per home pack |
|---|---:|
| Daybreak Roc | 0.4286% |
| Cairnroot Hydra | 0.4286% |
| Hourless Magistrate | 0.4286% |
| Trenchwake Kraken | 0.3300% |

With the default canonical catalogue, the largest relative decline of any existing Super Rare or higher card in an eligible pack is 20%; actual odds differ if an administrator customizes the catalogue or configured rarity rates. [Full per-card, per-pack odds](MAJOR_EXPANSION_PULL_ODDS.csv) are calculated directly from BoosterDraw and PackCover. Common odds represent at least one copy among four independent Common rolls; premium odds equal the rarity probability multiplied by the card's ticket share. This is not a claim that the entire game has been speed-benchmarked or that live competitive balance is final.

## Validation

- 139 automated tests passed with an isolated PostgreSQL database, including repeatable migration, stable identities, rendering, expansion effect conditions, undo and AI deck building.
- 350,000 simulated five-card booster openings across seven packs confirmed all 40 new cards are obtainable and guarantees remain intact.
- 80 representative catalogue Skirmish simulations across four elements and all four difficulty levels completed.
- Isolated Chrome test: all 40 artwork assets decoded in catalogue (including descending level order across pages), Deck Builder, Collection, Skirmish hand and summon, pack-shop inspection, individual reveal and reveal-all; responsive catalogue and inspection at 390 × 844 passed. Zero uncaught browser exceptions. Three sampled rip-to-first-reveal cycles completed in 3.19–3.58 seconds, including the intended rip animation; this is not a before/after benchmark.
- No player database, Git commit or remote push was performed. Flyway applies V18 when the application next starts.
