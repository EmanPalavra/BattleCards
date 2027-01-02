# Targeted artwork reconstruction

Completed 2027-01-01. Only illustration assets and their CSS/preload references were changed.

- Monsters (6): Sootbound Squire (10), Kelp Bladesmith (29), Glasswake Leviathan (34), Thorn Runner (51), Bracken Archer (57), Mistral Hart (64).
- Spells (12): War Chant (76), Mending Sigil (77), Tidal Insight (78), Ember Pulse (79), Forged Momentum (84), Cinder Covenant (85), Current Compass (86), Mist Gate (87), Grave Lantern (88), Veil Pact (89), Verdant Bulwark (90), Thorn Rebirth (91).
- Traps (12): Aegis Seal (80), Snare Rune (81), Mirror Ward (82), Thorn Rebuke (83), Ashen Ambush (92), Furnace Echo (93), Riptide Bind (94), Undertow Gate (95), Phantom Toll (96), Crypt Reversal (97), Rootsnare (98), Canopy Sanctuary (99).

All replacements are distinct 1024 × 1024 WebP illustrations. Twenty-four support cards previously used three composite atlases; their individual artwork mappings now use the same mechanism as monsters. The original atlases remain intact. Mirror Ward, Mist Gate and Verdant Bulwark had slightly rectangular source illustrations, so they were center-cropped to square before conversion. The rest were generated square. No card rules, stats, IDs, rarity, frame, card layout, or pack contents were changed.

## Backup

`TARGETED_ART_ORIGINALS.zip` contains the original six monster illustrations, three support atlases, and the original three CSS/JS files (the latter two use the suffix `-before`).

## Verification

- All 30 WebPs decode at 1024 × 1024; unique file hashes. All other original artwork files and 114 Java/template/migration files retained their original hashes.
- Automated Java test suite: 139 passed, 0 failed.
- Chrome catalogue, individual inspection, collection, and deck builder: all 30 images decoded and mapped to their correct IDs.
- Skirmish: monster summon, support draw and hand rendering; pack shop inspection, two booster openings, individual flip and reveal-all including Aegis Seal and Grave Lantern, and mobile inspection passed. No uncaught browser errors during that test run.
- Pack rip + first individual reveal completed in 3.77 s and 3.37 s (includes deliberate animation).

## Artwork measurements

| Metric | Previous | New |
|---|---:|---:|
| Active 30-card artwork payload | 12,159,138 B | 6,757,964 B |
| Support artwork payload | 11,154,462 B | 5,556,010 B |
| Cold single-support load + decode (median) | 31.6 ms | 27.0 ms |
| Cold concurrent load + decode of all affected image files (median) | 199.1 ms | 695.6 ms |

Loopback Chrome measurements used seven paired measured runs with browser caching disabled and alternated order, after an initial warm-up. The concurrent test is intentionally synthetic: three lower-resolution atlases plus six previous monster files versus thirty 1024-square independent files. The transfer payload dropped 44.42% overall and 50.19% for support artwork, but full concurrent decoding costs more because far more pixels are decoded. A cold individual support preview improved by ~14.6%. These are artwork-specific measurements, not whole-project load or stability claims.
