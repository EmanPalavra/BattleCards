# Ember artwork reconstruction 2.0

All 18 existing Ember monsters (art indices 6–20, 66, 70 and 74) have individually generated original illustrations. The art direction was established with Sunvault Wyrm, Furnace Seraph, Crownforge Giant, Ashglass Oracle and Hearth Wisp, reviewed in the actual BattleCards card frames before generating the remaining 13. Every final illustration was inspected at its 1024 × 1024 delivery resolution and compared at catalogue scale against Hollow and other relevant monsters.

## Artistic direction

| Monster | Individual visual concept |
|---|---|
| Sunvault Wyrm | Serpentine solar dragon, gilded anatomical scales, crescent horns, contained solar crest and eclipse. |
| Furnace Seraph | Ivory-gold celestial spear wielder, connected flame-feather wings and airborne attack. |
| Caldera Astronomer | Silver-haired solar scholar, structurally coherent brass armillary, midnight-blue robes. |
| Crownforge Giant | Crowned ancient siege furnace, dark iron and bronze, integrated hammer arm. |
| Ashglass Oracle | Obsidian-mirror oracle, plum ceremonial robes and restrained cyan reflection. |
| Cinder Bison | Massive horned volcanic bruiser with concentrated molten mineral formations. |
| Magma Tortoise | Grounded basalt-armored reptile, broad feet and restrained molten shell seams. |
| Ember Duelist | Agile swordswoman, believable fencing lunge and brass-hilted blade. |
| Brass Salamander | Jointed alchemical familiar with bronze chassis, copper tubing and thermal chamber. |
| Coalwing Harrier | Coal-black raptor, red-gold flight feathers and diving pose. |
| Kiln Jackal | Lean, long-eared kiln predator, ceramic crest and controlled tail ember. |
| Ash Hound | Compact muscular charcoal guardian, broad jaw and ash plates. |
| Furnace Rat | Expressive heat-adapted familiar, copper tail and furnace equipment. |
| Hearth Wisp | Living cobalt-blue flame, individual curled crest and warm internal core. |
| Kiln Tinker | Resourceful forge apprentice with goggles, mechanical gauntlet and thermal tool. |
| Sootbound Squire | Modest scorched steel armor, physically gripped shield and short blade. |
| Cinder Moth | Four-winged supernatural moth, ember eyespots and feathery antennae. |
| Lantern Imp | Mischievous compact fiend with distinctive horns and physically carried lantern. |

The new collection intentionally uses multiple palettes and subjects instead of repeating orange lighting or volcanic scenes. The existing game data is authoritative; no effects or balance values were changed to match earlier descriptions in the creative brief.

## Assets and performance

- All 18 PNG generation sources were square and at least 1024 × 1024; the delivered assets are decoded and verified 1024 × 1024 WebP, quality 89.
- Original WebP bytes: **3,894,726**. Reconstructed WebP bytes: **3,755,338**. Total reduction **3.6%**; some individual files are larger because of their richer illustration detail.
- Seven measured paired runs in headless Chrome, loading and decoding the 18 images sequentially with cache disabled from a local loopback server: median total **438.0 ms before / 438.3 ms after**. Per-image median **23.5 ms before / 24.7 ms after**. These figures describe the controlled local artwork test, not overall page performance or real-world network latency.
- Existing artwork filenames, CSS selectors, cache/preload behavior, card frames, typography, rarity rendering, card IDs, gameplay, booster probabilities and player data remain unchanged. Banners or featured displays that already reference a replaced asset will naturally display its new illustration.

## Validation

- **129/129** automated tests passed on an isolated PostgreSQL test database, including two Ember reconstruction regression tests.
- Headless browser validation verified 18/18 correct images in Card Catalogue, Deck Builder and Player Collection; full inspection and optional effect display; Skirmish hand and a deployed Ember monster; Pack Shop lazy preview; individual card flip and all five completed pack slots; and responsive catalogue and detail layout. No JavaScript exceptions were reported during the completed browser checks.
- The original assets were preserved byte-for-byte in [EMBER_V2_ORIGINALS.zip](EMBER_V2_ORIGINALS.zip). Restore only the matching archive files into `src/main/resources/static/images/cards/` if necessary.
- [Complete before/after artwork comparison](EMBER_V2_ARTWORK_COMPARISON.html).
