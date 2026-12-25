# Tide family artwork reconstruction

The [Tide refinement](TIDE_PREMIUM.md) documents the six later artwork edits and the current combat values.

[All 18 Tide cards in the BattleCards frames](TIDE_KARTICE.webp) · [All artwork comparisons](TIDE_PRIJE_POSLIJE.webp) · [Moonwell Sovereign and Starfall Nautilus close comparison](TIDE_ZASTICENE_KARTE.webp) · [Original artwork backup and SHA-256 checksums](TIDE_ORIGINALS.zip)

Each image was generated or edited separately with built-in ImageGen using its original 1024 × 1024 artwork as the character reference. The installed artwork remains square WebP at the existing index. The collection sheet uses the same Thymeleaf and CSS card faces as the game. [Individual ImageGen directions](TIDE_IMAGE_PROMPTS.md)

| Card | Rarity | Updated illustration |
|---|---|---|
| [Shell Courier](../src/main/resources/static/images/cards/bc-21.webp) | Common | The courier runs through a peach-lit fish market with her shell cape, scroll satchel and its leather strap. |
| [Reed Lurker](../src/main/resources/static/images/cards/bc-22.webp) | Common | A low mauve reptile creeps out of ochre reeds, with its yellow eye and reedlike frills visible at the waterline. |
| [Salt Finch](../src/main/resources/static/images/cards/bc-23.webp) | Common | The small crested bird banks past chalk cliffs with layered primaries and its distinctive forked tail. |
| [Foam Sprite](../src/main/resources/static/images/cards/bc-24.webp) | Common | A seafoam spirit draws a ripple in a shaded rockpool, with one continuous water tail. |
| [Silt Scout](../src/main/resources/static/images/cards/bc-25.webp) | Common | The scout braces on driftwood, looking across a saltmarsh with his rope and field gear. |
| [Canal Toad](../src/main/resources/static/images/cards/bc-26.webp) | Common | The squat lavender toad owns an ochre canal lock, framed by green water and its golden brow coral. |
| [Pearl Watcher](../src/main/resources/static/images/cards/bc-27.webp) | Super Rare | An intimate profile shows the watcher cupping one pearl beneath a coral ledge. |
| [Riptide Stag](../src/main/resources/static/images/cards/bc-28.webp) | Rare | Golden antlers lead a four-legged leap across a shallow estuary. |
| [Kelp Bladesmith](../src/main/resources/static/images/cards/bc-29.webp) | Rare | A silver-bearded veteran grips his hammer and kelp-bound blade in a coastal forge. |
| [Brine Seer](../src/main/resources/static/images/cards/bc-30.webp) | Super Rare | A braided salt diviner works over her silver bowl in a cave overlooking a tidal marsh. |
| [Drowned Librarian](../src/main/resources/static/images/cards/bc-31.webp) | Super Rare | An undead scholar consults a weathered book deep in a submerged archive. |
| [Squall Manta](../src/main/resources/static/images/cards/bc-32.webp) | Super Rare | A long-tailed manta banks over a storm sea with silver edges and an indigo underside. |
| [Abalone Colossus](../src/main/resources/static/images/cards/bc-33.webp) | Ultra Rare | A low viewpoint shows the guardian's pearlescent shell, articulated stone arms and scale against the canyon floor. |
| [Glasswake Leviathan](../src/main/resources/static/images/cards/bc-34.webp) | Secret Rare | A continuous body curve leads from the crystalline dragon's jaw and crest into an underwater chasm. |
| [Moonwell Sovereign](../src/main/resources/static/images/cards/bc-35.webp) | Astral Rare | The original moonlit silhouette and costume frame subtler hand anatomy, cleaner ink and softer cloth folds. |
| [Glassfin Runner](../src/main/resources/static/images/cards/bc-67.webp) | Common | A streamlined flying fish with transparent fins cuts across a reef with warm coral. |
| [Floodgate Sentry](../src/main/resources/static/images/cards/bc-71.webp) | Super Rare | A broad mechanical crab carries blue steel plates and antique bronze joints through a working lock. |
| [Starfall Nautilus](../src/main/resources/static/images/cards/bc-75.webp) | Astral Rare | The original eye, celestial ocean and ribbon tentacles surround a sharper, planar crystal spiral. |

## Review

Moonwell Sovereign and Starfall Nautilus were reviewed against their original compositions before the broader reconstruction. A Starfall version with softened crystal facets was rejected. Riptide Stag was regenerated after the first pass showed an extra rear limb.

The 18 active Tide entries, rarity assignments and printed stats were checked against the project's isolated PostgreSQL database and inspected in the rendered collection. The default local database endpoint was unavailable. File hashes verified that the production changes were limited to the 18 Tide WebP assets.
