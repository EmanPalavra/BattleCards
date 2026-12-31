# Ironwood artwork reconstruction

All 17 active Ironwood monster illustrations were individually reconstructed in an original retro fantasy TCG visual direction. The artwork prioritizes readable silhouettes, clean cel shading, deliberate colors and distinct monster personalities over repeated scenic detail. No existing franchise characters or card artwork are used.

| Artwork index | Monster | Visual focus |
| --- | --- | --- |
| 51 | Thorn Runner | Agile scout, thorn bracers, running action |
| 52 | Bark Beetle | Organic segmented bark insect |
| 53 | Flint Hare | Flint markings, powerful leaping silhouette |
| 54 | Pollen Sentry | Botanical shield guardian |
| 55 | Root Fox | Branching tail and expressive fox anatomy |
| 56 | Sapling Smith | Working blacksmith, hammer and stone gauntlet |
| 57 | Bracken Archer | Ready bow, drawn arrow and focused expression |
| 58 | Verdigris Boar | Charging boar, tusks and oxidized copper |
| 59 | Pinebound Swordsman | Distinct sword, pine motif shoulder armor |
| 60 | Copper Badger | Grounded defender, copper plates and digging claws |
| 61 | Canopy Sentinel | Airborne botanical owl guardian |
| 62 | Alloy Ram | Articulated mechanical siege ram |
| 63 | Orchard Bastion | Massive shield-bearing defensive construct |
| 64 | Mistral Hart | Ivory antlered beast in diagonal motion |
| 65 | Tangleroot Behemoth | Monumental root and stone titan |
| 68 | Briar Lantern | Living thorn-legged lantern |
| 73 | Grove Ironclad | Bronze mechanical beetle with emerald core |

## Integration and verification

- The existing `src/main/resources/static/images/cards/bc-*.webp` filenames and CSS mappings are unchanged.
- All 17 replacement images decode successfully as square 1024 × 1024 WebP assets. They occupy 2,431,810 bytes instead of 8,360,182 bytes (70.9% smaller).
- No card names, IDs, rarity, stats, effects, deck rules, database migrations, pack pools or booster cover assets were changed for this artwork update. Card frames and foil remain the responsibility of the existing renderer.
- `IRONWOOD_ORIGINALS.zip` contains the original 17 files, byte-for-byte verified against the backup. `IRONWOOD_ARTWORK_COMPARISON.html` is a standalone before/after gallery.
- The generated full-resolution PNG intermediates are in `target/ironwood-art-audit/`, which is excluded from Git. The deployed WebP assets are in the ordinary source resource directory.
- `git diff --check` completed without whitespace errors. All production and test sources were compiled with JDK 21, and the complete JUnit suite passed against an isolated PostgreSQL 19 database: 123 tests passed, zero failures and zero skipped.
- Regression tests verify that all 17 original artwork indices map to packaged WebP assets and render correctly in full cards, mini cards, arena units, booster results and the filtered catalogue. The pagination integration assertion now checks the current page rather than the removed legacy page label.
- A real Chromium session connected to the isolated application verified all 17 exact WebP URLs and their decoded 1024 × 1024 dimensions in the filtered Catalogue, Deck Builder and player collection. The detailed card inspection, the four cards in an Ironwood Skirmish opening hand and a deployed Ironwood card on the arena field were also verified. Actual Ironwood booster purchases displayed Root Fox, Sapling Smith, Flint Hare and Copper Badger at their expected resolution. The last reveal reached its completed phase and all five returned card images decoded successfully. The optional mobile browser check was not completed.
- The standard offline Maven lifecycle remains blocked by missing cached compiler-plugin dependencies. The verification used the existing local application and JUnit dependencies directly; no project dependency versions or production database records were changed.

To restore the previous illustrations, extract the 17 files from `IRONWOOD_ORIGINALS.zip` to `src/main/resources/static/images/cards/`, replacing only those named files, then rebuild or restart the application.
