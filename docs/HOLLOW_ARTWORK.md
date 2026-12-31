# Hollow artwork reconstruction

All 17 Hollow monsters (art indices 36–50, 69 and 72) now have individually generated original dark-fantasy illustrations. The five reference designs were Bellcrypt Regent, Nightglass Weaver, Crypt Locksmith, Dusk Mummer and Moss Candle. The remaining designs retain each monster's recognizable concept while giving it a distinct silhouette, palette, composition and visual personality.

## Asset integrity

- All 17 replacement images decode successfully as 1024 × 1024 WebP, encoded at quality 91.
- Total artwork payload: 8,286,774 bytes before; 4,909,870 bytes after (40.8% smaller).
- The existing artwork paths, card identity, rarity, frame, foil, stats, mechanics, pack configuration and application code were preserved.
- [Before/after gallery](HOLLOW_ARTWORK_COMPARISON.html) compares every illustration.
- [Original artwork backup](HOLLOW_ORIGINALS.zip) contains exactly 17 verified original assets. To restore the original artwork, extract the archive into `src/main/resources/static/images/cards/`, replacing only the files in the archive.

## Regression coverage

The dedicated `HollowArtworkTest` verifies WebP packaging, unchanged CSS mapping, and rendering of full, mini, arena and booster card fragments for every Hollow monster. The entire 127-test suite passed on an isolated PostgreSQL test database; the two Hollow-specific tests also passed again after replacement. The payload reduction measures artwork bytes only, not overall page-load latency or visual rendering speed.

Headless Chrome with a separate PostgreSQL browser-test database verified all 17 images in the catalogue, collection and deck builder; detailed card inspection; four Hollow cards in the Skirmish hand and a summoned unit on the field; a successful Hollow Vault pack reveal containing Moss Candle; and mobile catalogue layout without horizontal overflow. No JavaScript exceptions were reported during the completed checks. The existing catalogue banner reuses Bellcrypt Regent's artwork, so its image naturally updates too; its layout and styling are unchanged.
