# BattleCards artwork

The Ember reconstruction replaced 18 active Ember portraits and the archived Inferno Dragon at their existing indices. The [individual prompts and asset list](../../../../../docs/EMBER_ARTWORK.md) and [before-and-after comparison](../../../../../docs/EMBER_PRIJE_POSLIJE.webp) record this pass.

The dashboard uses the supplied Infernal Dragon Against the Eclipse illustration, encoded as `infernal-dragon-eclipse.webp` (1774×887). The fire layers are rendered separately in CSS. The login and registration layout uses `moonwell-sovereign-login.webp` (1024×1536), with the Moonwell Sovereign overlooking the Tide Archive and its astrolabe.

The current card renderer uses the 76 individual WebP illustrations in `cards/`, with the stable artwork index in each filename. The seven booster fronts are in `boosters/`. Every front depicts its matching chase card. The original atlas tiles served as identity references for the individual ink-and-cel redraws. The [card design manifest](../../card-designs.txt) records card names, family, rarity, themes and exclusive covers by index. Titles, crimp edges and foil finishes are rendered by the application.

The built-in image generator redrew the four First Edition sheets for Ember Court, Tide Archive, Hollow Vault and Ironwood March from the earlier BattleCards illustrations. The edit prompts keep tile order, poses, silhouettes, props and elemental palettes while adding tapered brush lines, crosshatching, cel shading and a matte print finish. Each 4×4 sheet uses its first 15 tiles for `starter-cards.txt`.

`first-edition-expansion.webp` uses the same matte ink treatment. Its first ten tiles match `expansion-cards.txt` in order, from Kiln Tinker to Starfall Nautilus.

`ember-court-banner.webp` is the 1774×887 ink-and-cel redraw of the obsidian dragon over the citadel in `first-edition-hero.webp`. `tide-archive-login.webp` is a standalone 1024×1536 redraw of the flooded aqueduct and astrolabe from the lower-right tile of the Tide sheet. Both use the original BattleCards scenes and are encoded in WebP at their generated dimensions.

`first-edition-wrapper-art.webp` is a separate 2×2 portrait sheet featuring the Sunvault Wyrm, Moonwell Sovereign, Bellcrypt Regent and Mistral Hart. The card frames, foil reflections and animation are rendered in HTML and CSS.

`origins-atlas.webp` is the 3×2 matte redraw for the six retired cards that players may still own.
