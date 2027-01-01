# Tide V2 — definitive artistic reconstruction

- [Complete before/after comparison](TIDE_V2_ARTWORK_COMPARISON.html)
- [Individual creative briefs](TIDE_V2_CREATIVE_BRIEFS.md)
- [Backup of all 18 pre-reconstruction assets](TIDE_V2_ORIGINALS.zip)

All 18 Tide monsters were assessed. Fifteen individually generated illustrations were replaced; Pearl Watcher (#27), Squall Manta (#32) and Starfall Nautilus (#75) remain byte-for-byte identical. Each asset uses its existing path and 1024×1024 WebP dimensions. No application code, CSS, card metadata, rarity treatments, pack probabilities or gameplay logic was changed.

The collection uses three complementary approaches: expressive stylized familiars, retro anime fantasy humanoids, and more sophisticated illustrated legendary monsters and constructs. The five initial benchmarks (Moonwell Sovereign, Glasswake Leviathan, Floodgate Sentry, Brine Seer and Foam Sprite) were evaluated together before generating the remaining ten artworks. All final illustrations were inspected individually at full resolution and together at card scale against the Tide, Hollow, Ember and Ironwood collections.

## Verification

| Metric | Before | After |
| --- | ---: | ---: |
| Total bytes for 18 illustrations | 6,923,630 | 3,637,226 |
| Median sequential browser load and decode (18 assets) | 622.0 ms | 424.6 ms |

Artwork size: 47.5% lower. Measured median load/decode time: 31.7% lower in a local loopback benchmark of seven paired measured rounds, with browser cache disabled. This is an artwork-only measurement, not a whole-application performance claim.

All 18 source assets passed WebP decoding, dimensions, correct CSS mapping and backup/hash checks. The existing regression suite passed 129/129 tests. The actual application was also tested using an isolated PostgreSQL database and browser: desktop catalogue (18/18), enlarged card and effect toggle, Deck Builder (18/18), player collection (18/18), Skirmish hand and deployed card, pack inspection, individual reveal, complete five-card reveal and responsive mobile catalogue/preview. No browser JavaScript exceptions were recorded during that run.

To restore the previous illustrations, extract the verified ZIP into `src/main/resources/static/images/cards/`, retaining the original file names.
