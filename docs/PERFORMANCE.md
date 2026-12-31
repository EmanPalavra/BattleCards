# BattleCards performance and stability

## Changes

| Area | Optimization |
| --- | --- |
| Pack opening | Bounded animation waits, revision checks, reveal recovery, two artwork preparation workers with per-card priority and deduplication, and bulk reveals spread across short tasks. The original 3D geometry and foil remain; the outer grid reuses its measured column width while the original typography fitter runs and recalculates the width when the hand resizes. Existing pack contents, individual rarity timings and reward rules remain unchanged. |
| Pack shop | Coin claims return only the required HTML. Repeated purchases use a fresh document instead of replacing a live 3D scene, after the in-place transition reproduced a renderer stall. Card inspection previews are loaded on demand using the original card template; a small per-page cache avoids repeat downloads. Decorative shop animations pause during opening. |
| Audio | Sound preparation is asynchronous and decoded sequentially. Arena actions no longer wait for every sound to decode. Sound-device failures cannot stop the gameplay flow. |
| Cards and collection | The original text-fitting algorithm and rendering behavior are retained; the pack opening's measured grid track avoids repeated intrinsic sizing without replacing the shared card layout. Existing artwork files and rarity treatments are unchanged by the performance pass. |
| Deck builder | Card input elements and searchable strings are reused, and the selected list is updated in one DOM operation. Saved deck validation fetches only relevant ownership quantities. |
| Arena | Partial board responses, bounded animation and request waits, paused replays when hidden, and idempotent result lookup before the account lock. |
| Overview and profile | Combined collection totals, reused rarity totals, recent battle queries without unnecessary counts, and a limited leaderboard preview query. |
| HTTP | Compression for sufficiently large supported text responses; static resources can be stored and revalidated instead of downloading unchanged files again. |

## Performance verification

Measure on the same dataset and device, comparing both cold and warm requests. Use the browser's Network, Performance and Memory panels, including repeated animated openings and arena turns. In the database inspect actual query plans using `EXPLAIN (ANALYZE, BUFFERS)` on representative **read** queries in a test environment. Check 95th-percentile latency under load rather than relying only on a single local request.

Local checks on an isolated PostgreSQL database: 125 automated tests passed. The shop's original full HTML was approximately 488,000 characters; removing eager card preview templates reduced it to approximately 334,000 characters (about 32% less). A shop-only state update without an opening panel was approximately 5,900 characters. These are uncompressed HTML character counts, not a measured reduction in browser frame time or network transfer bytes.

### Pack reveal root cause and measured fix

The December 31 follow-up reproduced the reported 3–8 second pauses using an actual purchased Ironwood pack from an isolated PostgreSQL database. Chromium's Performance domain measured several seconds of **layout**, while JavaScript execution took only tens of milliseconds. The shared text fitter repeatedly changes font-size variables and reads overflow; nested automatic grid tracks in the 3D scene repeatedly recalculated their intrinsic sizes. A diagnostic run disabling fitting reduced the first reveal to 0.65 s, but was rejected because it would alter the card design. Explicit `minmax(0,1fr)` tracks were also rejected because they changed the card width. The final implementation records the original grid track width and reuses it during fitting; the width is recalculated when the hand resizes. No card CSS, artwork, foil or animation timing was changed in this follow-up.

The following measurements use the **same five-card server-rendered fixture** in isolated headless Chromium with software rendering. The first three baseline reveals completed; a later reveal timed out. The final version completed three full passes (15 reveals), including cold and warm cache. The median comparison below uses the matching first three cards in the cold pass, not dissimilar rarity distributions.

| Metric | Before | After | Reduction |
| --- | ---: | ---: | ---: |
| Click to completed reveal, matched first three cards (median) | 7,006 ms | 525 ms | 92.5% |
| Layout processing, same three cards (median) | 6,186 ms | 88 ms | 98.6% |
| First card, 390 px mobile viewport (one measured pair) | 6,709 ms | 857 ms | 87.2% |

Warm-cache desktop results (10 reveals): median click-to-flip 78 ms, p95 by nearest rank 94 ms; median full reveal 504 ms, p95 538 ms. All 15 desktop reveals finished in 472–589 ms. Mobile completed all five reveals in 565–857 ms, and a viewport change refreshed the locked tracks. A separate synthetic five-rarity presentation fixture exercised Super, Ultra, Secret, Ultimate and Astral effects without changing real reward probabilities: 704–1,492 ms full reveal, including their original cinematic timings. These are fixture/browser measurements, not production latency guarantees. The small sample does not establish a reliable tail distribution; the software renderer also cannot establish GPU FPS on the player's actual device.

Before/after screenshots and computed geometry confirmed the same integer card face dimensions, artwork frame, typography sizes and rarity styling on desktop. At the mobile test width, the browser's serialized grid width differed by 1/64 CSS px, changing fitted rules text by 0.01 px; the card face's integer dimensions remained identical. The outer slot could be 1–2 px taller after avoiding the original intrinsic overflow. No global card design rules were modified.

The repeated-purchase and frontend stress results are separate from the fixed-fixture benchmark. Four consecutive real Ironwood purchases passed on the isolated database, including repeated clicks, an interrupted reveal, reveal-all and skip. Each deducted exactly 180 coins and every five-card result was available with no JavaScript exceptions. The two direct skip sessions completed in 613 and 593 ms. `tools/pack-reveal-profile.mjs` can profile an already purchased, sealed pack on a dedicated Chromium test tab with remote debugging enabled (`node tools/pack-reveal-profile.mjs http://127.0.0.1:9222`). It records reveal, layout, script and heap metrics and verifies that the reveal sequence doesn't issue backend writes. The tool itself passed a separate five-card cold run (median 544 ms, zero writes and zero JavaScript exceptions). Run it only on a dedicated test tab; it intentionally reveals the purchased cards.

The full Java/JPA regression suite was recompiled and rerun against an isolated PostgreSQL database: **125/125 passed**. The prior shop HTML savings and query-plan results remain valid; no new backend performance claim is made from the reveal fixture. The isolated ownership aggregate plan used the existing account and ownership indexes and executed in 0.289 ms on its small test dataset. This is not a production database benchmark. The static asset inventory includes approximately 35 MiB of WebP, 16 MiB of PNG and 11 MiB of WAV. No image resolution, encoding, sound quality or source assets were reduced to achieve the reveal improvement.

## Further work as the project grows

- Keep full-resolution artwork for inspection; assess separate display-size derivatives only if measurements show image decode or transfer to be the bottleneck. Preserve the source assets.
- The current catalogue has a small card set, and level depends on the shared monster-design registry. Keep the exact descending-level ordering; if the catalogue grows substantially, consider persisting a derived level with a single authoritative update path and moving ordering and pagination into SQL.
- Battle statistics and the live leaderboard intentionally use authoritative historical records. Before introducing summary tables or caches, measure large histories and design transactional updates/reconciliation so rewards and rankings cannot become stale.
- Existing migration indexes cover account/card ownership and recent history. Add further indexes only when representative query plans justify the storage and write overhead.
- For deployment, enable Thymeleaf template caching outside the development profile and use content-versioned static resources if assets are deployed immutably. Keep personalized responses private and never cache coins, purchases or battle state across users.

## References

- [Web.dev: Animations and performance](https://web.dev/articles/animations-and-performance)
- [Web.dev: Compositor-only properties and layer count](https://web.dev/articles/stick-to-compositor-only-properties-and-manage-layer-count)
- [Hibernate ORM User Guide: fetching](https://docs.hibernate.org/orm/6.6/userguide/html_single/Hibernate_User_Guide.html#fetching)
- [Spring Boot: embedded web servers and HTTP response compression](https://docs.spring.io/spring-boot/how-to/webserver.html)
- [MDN: Last-Modified and conditional requests](https://developer.mozilla.org/en-US/docs/Web/HTTP/Reference/Headers/Last-Modified)
- [PostgreSQL: using EXPLAIN](https://www.postgresql.org/docs/current/using-explain.htm)
