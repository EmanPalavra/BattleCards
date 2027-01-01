package ba.unze.battlecards;
import ba.unze.battlecards.service.CollectionAlbumService.AlbumSet;
import ba.unze.battlecards.model.PackCover;
import ba.unze.battlecards.repository.*;
import ba.unze.battlecards.service.CollectionService;
import ba.unze.battlecards.model.CollectionMilestone;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.UUID;
import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named="BATTLECARDS_RUN_IT",matches="true")
class PostgresIntegrationTest {
    @Test
    @org.springframework.transaction.annotation.Transactional
    void majorExpansionMigrationHasStableIdsAndIsRepeatable() throws Exception {
        var ids=java.util.stream.IntStream.rangeClosed(100,139).boxed().toList();
        var expanded=cards.findActiveByDesignIndexIn(ids);
        assertEquals(40,expanded.size());
        var original=jdbc.queryForList("SELECT id,design_index,attack,defense,name FROM cards WHERE design_index BETWEEN 0 AND 75 ORDER BY id");
        var first=jdbc.queryForList("SELECT id,design_index,attack,defense,name FROM cards WHERE design_index BETWEEN 100 AND 139 ORDER BY id");
        var sql=new org.springframework.core.io.ClassPathResource("db/migration/V18__major_monster_expansion.sql")
            .getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        jdbc.execute(sql.substring(sql.indexOf("INSERT INTO cards")));
        assertEquals(first,jdbc.queryForList("SELECT id,design_index,attack,defense,name FROM cards WHERE design_index BETWEEN 100 AND 139 ORDER BY id"));
        assertEquals(original,jdbc.queryForList("SELECT id,design_index,attack,defense,name FROM cards WHERE design_index BETWEEN 0 AND 75 ORDER BY id"));
        for(var card:expanded) {
            var design=ba.unze.battlecards.model.MonsterDesign.of(card);
            assertNotNull(design);
            assertEquals(design.attack(),card.getAttack());
            assertEquals(design.defense(),card.getDefense());
            assertEquals(design.level(),card.getLevel());
            assertTrue(card.isEffectMonster());
        }
        mvc.perform(get("/cards").param("q","Cinderclack").with(user("admin").roles("ADMIN")))
            .andExpect(status().isOk()).andExpect(content().string(containsString("Cinderclack")));
    }
    @Test
    void compactShopAndArenaUpdatesRetainInteractiveContent() throws Exception {
        var full = mvc.perform(get("/packs").with(user("admin").roles("ADMIN")))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertTrue(full.contains("data-inspect-url"));
        assertFalse(full.contains("<template id=\"preview-card-"));
        var card = cards.findActive().getFirst();
        mvc.perform(get("/packs/cards/{id}/preview", card.getId()).with(user("admin").roles("ADMIN")))
            .andExpect(status().isOk())
            .andExpect(content().string(containsString("trading-card")))
            .andExpect(content().string(containsString(card.getName())));
        var compact = mvc.perform(get("/packs").with(user("admin").roles("ADMIN"))
                .header("X-BattleCards-Fragment", "shop-update"))
            .andExpect(status().isOk())
            .andExpect(content().string(containsString("data-pack-purchase")))
            .andExpect(content().string(containsString("purchaseKey")))
            .andExpect(content().string(containsString("class=\"wallet\"")))
            .andReturn().getResponse().getContentAsString();
        assertTrue(compact.length() < full.length() / 4);
        mvc.perform(get("/skirmish/arena").with(user("admin").roles("ADMIN"))
                .header("X-BattleCards-Fragment", "arena-update"))
            .andExpect(status().isOk())
            .andExpect(content().string(containsString("data-arena-content")))
            .andExpect(content().string(containsString("class=\"wallet\"")))
            .andExpect(content().string(org.hamcrest.Matchers.not(containsString("sidebar-brand"))));
    }

    @Test
    @org.springframework.transaction.annotation.Transactional
    void overviewFeaturesEveryActiveAstralAndUltimateCard() throws Exception {
        var astral = ba.unze.battlecards.model.Rarity.ASTRAL_RARE;
        var ultimate = ba.unze.battlecards.model.Rarity.ULTIMATE_RARE;
        var newCard = cards.saveAndFlush(ba.unze.battlecards.model.Card.custom(
            "Featured test card", "Ember", ultimate, 1000, 1000, "Test", 0));
        var retired = ba.unze.battlecards.model.Card.custom(
            "Retired featured test card", "Ember", astral, 1000, 1000, "Test", 1);
        retired.retire();
        cards.saveAndFlush(retired);
        var expected = cards.findActive().stream()
            .filter(card -> card.getRarity() == astral || card.getRarity() == ultimate)
            .map(ba.unze.battlecards.model.Card::getId).collect(java.util.stream.Collectors.toSet());

        var result = mvc.perform(get("/").with(user("admin").roles("ADMIN")))
            .andExpect(status().isOk()).andExpect(content().string(containsString("data-featured-original")))
            .andExpect(content().string(containsString("data-pack-showcase")))
            .andExpect(content().string(containsString("pack-stage-tilt")))
            .andExpect(content().string(org.hamcrest.Matchers.not(containsString("data-featured-toggle"))))
            .andExpect(content().string(org.hamcrest.Matchers.not(containsString("View catalogue"))))
            .andReturn();
        var featured = (java.util.List<?>) result.getModelAndView().getModel().get("featuredCards");
        var actual = featured.stream().map(card -> ((ba.unze.battlecards.model.Card) card).getId()).toList();
        assertEquals(expected, new java.util.HashSet<>(actual));
        assertEquals(expected.size(), actual.size());
        assertTrue(actual.contains(newCard.getId()));
        assertFalse(actual.contains(retired.getId()));
        assertTrue(actual.size() > 4);
    }

    @Test void playerProfileProgressAndLeaderboardUsePersistedActivity() throws Exception {
        String username = "progress_" + UUID.randomUUID().toString().substring(0, 8);
        var account = users.save(new ba.unze.battlecards.model.UserAccount(username, "hash", "USER"));
        var card = cards.findActive().getFirst();
        var owned = new ba.unze.battlecards.model.UserCard(account, card);
        owned.increment();
        collection.save(owned);
        openings.save(new ba.unze.battlecards.model.PackOpening(account, "Test pack", java.util.List.of(card), 90, UUID.randomUUID()));
        openings.save(new ba.unze.battlecards.model.PackOpening(account, "Test pack", java.util.List.of(card), 90, UUID.randomUUID()));
        for (String outcome : java.util.List.of("VICTORY", "DEFEAT", "DRAW")) {
            jdbc.update("""
                INSERT INTO arena_battles(match_id,account_id,deck_id,deck_name,rival_name,difficulty,outcome,
                    starting_hp,player_hp,rival_hp,rounds,duration_seconds,deployments,attacks,reward,completed_at,reason)
                VALUES (?, ?, 1, 'Test deck', 'Rival', 'HARD', ?, 6000, 1000, 1000, 4, 90, 3, 2, 0, now(), 'Test')
                """, UUID.randomUUID(), account.getId(), outcome);
        }
        var result = mvc.perform(get("/profile").with(user(username))).andExpect(status().isOk())
            .andExpect(content().string(containsString("Collection mastery")))
            .andExpect(content().string(org.hamcrest.Matchers.not(containsString("Change password")))).andReturn();
        mvc.perform(get("/profile/settings").with(user(username))).andExpect(status().isOk())
            .andExpect(content().string(containsString("Change password")))
            .andExpect(content().string(containsString("data-avatar-form")));
        mvc.perform(get("/profile/settings")).andExpect(status().is3xxRedirection());
        var profile = (ba.unze.battlecards.service.PlayerProfileService.Profile) result.getModelAndView().getModel().get("profile");
        assertEquals(220, profile.stats().experience());
        assertEquals(2, profile.level().number());
        assertEquals(70, profile.level().withinLevel());
        assertEquals(2, profile.stats().packs());
        assertEquals(3, profile.stats().battles());
        assertEquals(1, profile.stats().victories());
        assertEquals(1, profile.stats().defeats());
        assertEquals(1, profile.stats().draws());
        assertEquals(2, profile.stats().copies());
        assertEquals(1, profile.stats().uniqueCards());
        var boardResult = mvc.perform(get("/leaderboard").with(user(username)).param("q", username))
            .andExpect(status().isOk()).andExpect(content().string(containsString(username))).andReturn();
        var board = (ba.unze.battlecards.service.PlayerProfileService.Leaderboard) boardResult.getModelAndView().getModel().get("board");
        assertEquals(1, board.entries().getTotalElements());
        assertEquals(profile.stats().rank(), board.entries().getContent().getFirst().stats().rank());
        assertTrue(board.entries().getContent().getFirst().own());
        mvc.perform(get("/leaderboard")).andExpect(status().is3xxRedirection());
    }

    @Test void passwordChangeVerifiesCurrentPasswordAndRevokesLogins() throws Exception {
        String username = "password_" + UUID.randomUUID().toString().substring(0, 8);
        mvc.perform(post("/register").with(csrf()).param("username", username).param("password", "Testing123!"))
            .andExpect(redirectedUrl("/login?registered"));
        var first = mvc.perform(post("/login").with(csrf()).param("username", username).param("password", "Testing123!")
                .param("remember-me", "true")).andExpect(redirectedUrl("/")).andReturn();
        var session = (MockHttpSession) first.getRequest().getSession(false);
        var remembered = first.getResponse().getCookie("remember-me");
        assertNotNull(session);
        assertNotNull(remembered);
        var other = (MockHttpSession) mvc.perform(post("/login").with(csrf()).param("username", username)
            .param("password", "Testing123!")).andExpect(redirectedUrl("/")).andReturn().getRequest().getSession(false);
        mvc.perform(post("/profile/password").session(session).param("currentPassword", "Testing123!")
            .param("newPassword", "NewTesting123!").param("confirmPassword", "NewTesting123!"))
            .andExpect(status().isForbidden());
        mvc.perform(post("/profile/password").session(session).with(csrf()).param("currentPassword", "wrong")
            .param("newPassword", "NewTesting123!").param("confirmPassword", "NewTesting123!"))
            .andExpect(redirectedUrl("/profile/settings#security")).andExpect(flash().attributeExists("passwordError"));
        mvc.perform(post("/profile/password").session(session).with(csrf()).param("currentPassword", "Testing123!")
            .param("newPassword", "NewTesting123!").param("confirmPassword", "Mismatch123!"))
            .andExpect(flash().attributeExists("passwordError"));
        mvc.perform(post("/profile/password").session(session).with(csrf()).param("currentPassword", "Testing123!")
            .param("newPassword", "NewTesting123!").param("confirmPassword", "NewTesting123!"))
            .andExpect(redirectedUrl("/login?passwordChanged")).andExpect(cookie().maxAge("remember-me", 0));
        assertTrue(session.isInvalid());
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM persistent_logins WHERE username = ?", Integer.class, username));
        mvc.perform(get("/profile").session(other)).andExpect(redirectedUrl("/login?sessionExpired"));
        mvc.perform(get("/profile").cookie(remembered)).andExpect(status().is3xxRedirection());
        mvc.perform(post("/login").with(csrf()).param("username", username).param("password", "Testing123!"))
            .andExpect(redirectedUrl("/login?error"));
        mvc.perform(post("/login").with(csrf()).param("username", username).param("password", "NewTesting123!"))
            .andExpect(redirectedUrl("/"));
    }
    @Test void catalogueCombinesElementRarityAndNameAndGroupsLegacyElements() throws Exception {
        var legacy = cards.save(new ba.unze.battlecards.model.Card(
            "Catalogue Alias Sample", "Ice", ba.unze.battlecards.model.Rarity.RARE, 700, 650, "Test entry", 22));
        try {
            mvc.perform(get("/cards").with(user("admin").roles("ADMIN"))
                    .param("element", "Tide").param("rarity", "RARE").param("q", "Alias Sample"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("cards", org.hamcrest.Matchers.hasSize(1)))
                .andExpect(model().attribute("selectedElement", "tide"))
                .andExpect(content().string(containsString("Catalogue Alias Sample")))
                .andExpect(content().string(containsString("class=\"card-titlebar\"")))
                .andExpect(content().string(containsString("class=\"card-emblem\"")))
                .andExpect(content().string(containsString("1 card")));
            mvc.perform(get("/cards").with(user("admin").roles("ADMIN"))
                    .param("element", "hollow").param("rarity", "RARE").param("q", "Alias Sample"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("No matching cards")));
        } finally {
            cards.deleteById(legacy.getId());
        }
    }

    @Test void catalogueSortsByActualMonsterLevelBeforePagination() throws Exception {
        var ordered = new java.util.ArrayList<ba.unze.battlecards.model.Card>();
        int lastPage = 0;
        for (int page = 0; page <= lastPage; page++) {
            var result = mvc.perform(get("/cards").with(user("admin").roles("ADMIN"))
                    .param("p", String.valueOf(page)))
                .andExpect(status().isOk()).andReturn();
            var cardPage = (org.springframework.data.domain.Page<?>) result.getModelAndView().getModel().get("cardPage");
            lastPage = cardPage.getTotalPages() - 1;
            for (Object item : cardPage.getContent()) {
                ordered.add((ba.unze.battlecards.model.Card) item);
            }
        }
        assertTrue(ordered.size() > 24);
        assertEquals(cards.countActive(), ordered.size());
        assertEquals(ordered.size(), ordered.stream().map(ba.unze.battlecards.model.Card::getId).distinct().count());
        assertFalse(ordered.getFirst().isSupport());
        assertTrue(ordered.getLast().isSupport());
        int prior = Integer.MAX_VALUE;
        for (var card : ordered) {
            int level = card.getLevel();
            assertTrue(level <= prior, card.getName());
            prior = level;
        }

        var filtered = mvc.perform(get("/cards").with(user("admin").roles("ADMIN"))
                .param("element", "ironwood").param("type", "MONSTER"))
            .andExpect(status().isOk()).andReturn();
        var page = (org.springframework.data.domain.Page<?>) filtered.getModelAndView().getModel().get("cardPage");
        var levels = page.getContent().stream().map(item -> ((ba.unze.battlecards.model.Card) item).getLevel()).toList();
        assertFalse(levels.isEmpty());
        assertEquals(levels.stream().sorted(java.util.Comparator.reverseOrder()).toList(), levels);
    }

    @Test void balanceKeepsCardIdsAndSkirmishRequiresOwnedCards() throws Exception {
        String username = "arena_" + UUID.randomUUID().toString().substring(0, 8);
        var account = users.save(new ba.unze.battlecards.model.UserAccount(username, "hash", "USER"));
        var catalogue = cards.findAll();
        var lineup = java.util.List.of(6, 15, 20).stream()
            .map(index -> catalogue.stream().filter(card -> card.getArtIndex() == index).findFirst().orElseThrow()).toList();
        for (var card : lineup) collection.save(new ba.unze.battlecards.model.UserCard(account, card));
        var wyrm = lineup.getLast();
        assertEquals(2600, wyrm.getAttack());
        assertEquals(1600, wyrm.getDefense());
        assertEquals(7, wyrm.getRank());
        assertEquals(2, wyrm.getTributeCount());
        assertEquals(3100, jdbc.queryForObject("SELECT old_attack FROM monster_balance_v1_backup WHERE card_id = ?",
            Integer.class, wyrm.getId()));

        mvc.perform(get("/decks/new").with(user(username))).andExpect(status().isOk())
            .andExpect(content().string(containsString("Summon curve")))
            .andExpect(content().string(containsString("Affinity &amp; synergy")));
        mvc.perform(get("/skirmish").with(user(username))).andExpect(status().isOk())
            .andExpect(content().string(containsString("Your lineup")));
        var ids = lineup.stream().map(card -> card.getId().toString()).toArray(String[]::new);
        mvc.perform(post("/skirmish").with(user(username)).with(csrf()).param("rival", "HOLLOW")
                .param("cardIds", ids).param("stances", "GUARD", "STRIKE", "STRIKE"))
            .andExpect(status().isOk()).andExpect(model().attributeExists("result"))
            .andExpect(content().string(containsString("Round wins")));
        ids[0] = catalogue.stream().filter(card -> !lineup.contains(card)).findFirst().orElseThrow().getId().toString();
        mvc.perform(post("/skirmish").with(user(username)).with(csrf()).param("rival", "TIDE")
                .param("cardIds", ids).param("stances", "GUARD", "STRIKE", "STRIKE"))
            .andExpect(model().attribute("error", "Choose active cards from your own collection."));
        assertEquals(wyrm.getId(), collection.findCollection(username).stream()
            .filter(entry -> entry.getCard().getName().equals(wyrm.getName())).findFirst().orElseThrow().getCard().getId());
    }

    @Test void albumCountsUniqueCardsAndListsOnlyEligibleBoosters() throws Exception {
        String username = "album_" + UUID.randomUUID().toString().substring(0, 8);
        var account = users.save(new ba.unze.battlecards.model.UserAccount(username, "hash", "USER"));
        var owned = cards.findAll().stream().filter(card -> card.getArtIndex() == 66).findFirst().orElseThrow();
        var entry = new ba.unze.battlecards.model.UserCard(account, owned);
        entry.increment();
        collection.save(entry);

        var result = mvc.perform(get("/collection").with(user(username)))
            .andExpect(status().isOk())
            .andExpect(content().string(containsString("Collection album")))
            .andExpect(content().string(containsString("×2")))
            .andExpect(content().string(containsString("/packs#pack-")))
            .andReturn();
        java.util.List<?> sets = assertInstanceOf(java.util.List.class, result.getModelAndView().getModel().get("album"));
        var expansion = sets.stream().map(AlbumSet.class::cast)
            .filter(set -> set.code().equals("FE-X")).findFirst().orElseThrow();
        assertEquals(1, expansion.getCollected());
        assertEquals(10, expansion.cards().size());
        var bison = expansion.cards().stream().filter(slot -> slot.card().getArtIndex() == 70).findFirst().orElseThrow();
        assertEquals(0, bison.quantity());
        assertEquals(java.util.List.of(PackCover.EMBER, PackCover.WRATH),
            bison.sources().stream().map(ba.unze.battlecards.model.Pack::getCover).toList());
    }

    @Test void savesOrderedFavoritesFromTheOwnersCollection() throws Exception {
        String username = "favorites_" + UUID.randomUUID().toString().substring(0, 8);
        var account = users.save(new ba.unze.battlecards.model.UserAccount(username, "hash", "USER"));
        var available = cards.findAll().stream().filter(card -> !card.isRetired()).limit(3).toList();
        var first = available.get(0);
        var second = available.get(1);
        var unowned = available.get(2);
        collection.save(new ba.unze.battlecards.model.UserCard(account, first));
        collection.save(new ba.unze.battlecards.model.UserCard(account, second));

        mvc.perform(post("/profile/favorites").with(user(username)).with(csrf())
                .param("cardIds", second.getId().toString(), "", first.getId().toString()))
            .andExpect(redirectedUrl("/profile")).andExpect(flash().attributeExists("message"));
        mvc.perform(post("/profile/favorites").with(user(username)).with(csrf())
                .param("cardIds", unowned.getId().toString()))
            .andExpect(flash().attributeExists("error"));
        mvc.perform(post("/profile/favorites").with(user(username)).with(csrf())
                .param("cardIds", first.getId().toString(), first.getId().toString()))
            .andExpect(flash().attributeExists("error"));
        mvc.perform(get("/profile").with(user(username))).andExpect(status().isOk())
            .andExpect(content().string(containsString("2 of 5 on display")));
        mvc.perform(post("/profile/favorites").with(user(username)).with(csrf()).param("cardIds", "", ""))
            .andExpect(flash().attributeExists("message"));
        mvc.perform(get("/profile").with(user(username))).andExpect(content().string(containsString("0 of 5 on display")));
    }

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired UserAccountRepository users;
    @Autowired PackRepository packs;
    @Autowired CardRepository cards;
    @Autowired UserCardRepository collection;
    @Autowired PackOpeningRepository openings;

    @Test void savedDeckCrudAndArenaWorkflow() throws Exception {
        String username = "deck_" + UUID.randomUUID().toString().substring(0, 8);
        var account = users.save(new ba.unze.battlecards.model.UserAccount(username, "hash", "USER"));
        var available = cards.findActive().stream().filter(card -> !card.isSupport() && card.getRank() <= 3).limit(6).toList();
        assertEquals(6, available.size());
        for (var card : available) collection.save(new ba.unze.battlecards.model.UserCard(account, card));

        mvc.perform(get("/decks/new").with(user(username))).andExpect(status().isOk())
            .andExpect(content().string(containsString("Create deck")));
        mvc.perform(post("/decks").with(user(username)).with(csrf()).param("name", "Invalid")
                .param("counts[" + available.getFirst().getId() + "]", "2"))
            .andExpect(status().isOk()).andExpect(model().attributeHasErrors("form"));

        var create = post("/decks").with(user(username)).with(csrf()).param("name", "Storm formation");
        for (var card : available) create.param("counts[" + card.getId() + "]", "1");
        mvc.perform(create).andExpect(redirectedUrl("/decks"));
        Long id = jdbc.queryForObject("SELECT id FROM decks WHERE account_id = ?", Long.class, account.getId());
        assertNotNull(id);
        assertEquals(6, jdbc.queryForObject("SELECT count(*) FROM deck_cards WHERE deck_id = ?", Integer.class, id));
        mvc.perform(get("/decks").with(user(username))).andExpect(status().isOk())
            .andExpect(content().string(containsString("Storm formation"))).andExpect(content().string(containsString("Battle ready")));
        mvc.perform(get("/decks/{id}/edit", id).with(user(username))).andExpect(status().isOk())
            .andExpect(content().string(containsString("Storm formation")));
        mvc.perform(get("/decks/{id}/edit", id).with(user("admin").roles("ADMIN"))).andExpect(status().isNotFound());
        mvc.perform(delete("/decks/{id}", id).with(user("admin").roles("ADMIN")).with(csrf())).andExpect(status().isNotFound());

        var update = put("/decks/{id}", id).with(user(username)).with(csrf()).param("name", "Storm guard");
        for (var card : available) update.param("counts[" + card.getId() + "]", "1");
        mvc.perform(update).andExpect(redirectedUrl("/decks"));
        assertEquals("Storm guard", jdbc.queryForObject("SELECT name FROM decks WHERE id = ?", String.class, id));
        mvc.perform(get("/skirmish/arena").with(user(username)).param("deck", id.toString())).andExpect(status().isOk())
            .andExpect(content().string(containsString("Storm guard")));

        var session = new MockHttpSession();
        mvc.perform(post("/skirmish/arena/start").with(user(username)).session(session).with(csrf())
                .param("deckId", id.toString()).param("rival", "EMBER"))
            .andExpect(redirectedUrl("/skirmish/arena"));
        var response = mvc.perform(get("/skirmish/arena").with(user(username)).session(session)).andExpect(status().isOk())
            .andExpect(content().string(containsString("Your hand"))).andReturn();
        var match = (ba.unze.battlecards.service.ArenaMatch.View) response.getModelAndView().getModel().get("match");
        assertEquals(4, match.hand().size());
        assertTrue(match.tactics().isEmpty());
        assertTrue(response.getResponse().getContentAsString().contains("Spell / Trap"));
        assertTrue(response.getResponse().getContentAsString().contains("data-ability-dialog"));
        assertTrue(response.getResponse().getContentAsString().contains("level-pips"));
        assertFalse(response.getResponse().getContentAsString().contains("level-number"));
        assertTrue(response.getResponse().getContentAsString().contains("data-placement-dialog"));
        assertTrue(response.getResponse().getContentAsString().contains("Attack position"));
        assertTrue(response.getResponse().getContentAsString().contains("Defense position"));
        assertTrue(response.getResponse().getContentAsString().contains("data-support-index"));
        String arena = response.getResponse().getContentAsString();
        assertTrue(arena.contains("data-pile-side=\"PLAYER\""));
        assertTrue(arena.contains("data-pile-side=\"RIVAL\""));
        assertTrue(arena.contains("data-pile-kind=\"DECK\""));
        assertTrue(arena.contains("data-pile-kind=\"DISCARD\""));
        assertTrue(arena.contains("player-portrait"));
        assertTrue(arena.contains("arena-quick-nav"));
        assertTrue(arena.contains("data-hand-detail"));
        assertTrue(arena.contains("data-summon-label"));
        assertTrue(arena.contains("data-phase=\"DEPLOYMENT\""));
        assertFalse(arena.contains("<h1>Skirmish Arena</h1>"));
        mvc.perform(post("/skirmish/arena/action").with(user(username)).session(session).with(csrf())
                .param("matchId", match.matchId()).param("revision", "bad").param("action", "DEPLOY"))
            .andExpect(redirectedUrl("/skirmish/arena")).andExpect(flash().attributeExists("error"));
        mvc.perform(post("/skirmish/arena/action").with(user(username)).session(session).with(csrf())
                .param("matchId", match.matchId()).param("revision", "0").param("action", "DEPLOY")
                .param("lane", "0").param("handIndex", "0").param("stance", "STRIKE").param("target", ""))
            .andExpect(redirectedUrl("/skirmish/arena"));
        response = mvc.perform(get("/skirmish/arena").with(user(username)).session(session)).andExpect(status().isOk()).andReturn();
        match = (ba.unze.battlecards.service.ArenaMatch.View) response.getModelAndView().getModel().get("match");
        assertNotNull(match.lanes().getFirst().player());
        assertTrue(response.getResponse().getContentAsString().contains("warfront-unit is-strike"));
        assertEquals(3, match.hand().size());
        mvc.perform(post("/skirmish/arena/action").with(user(username)).session(session).with(csrf())
                .param("matchId", match.matchId()).param("revision", "0").param("action", "END_TURN"))
            .andExpect(flash().attributeExists("error"));
        mvc.perform(post("/skirmish/arena/action").with(user(username)).session(session).with(csrf())
                .param("matchId", match.matchId()).param("revision", "1").param("action", "END_TURN"))
            .andExpect(redirectedUrl("/skirmish/arena"));
        response = mvc.perform(get("/skirmish/arena").with(user(username)).session(session)).andExpect(status().isOk()).andReturn();
        match = (ba.unze.battlecards.service.ArenaMatch.View) response.getModelAndView().getModel().get("match");
        assertEquals(2, match.round());
        var survivingUnit = match.lanes().getFirst().player();
        if (survivingUnit != null) {
            assertTrue(survivingUnit.ready());
        } else {
            assertTrue(match.events().stream().anyMatch(event -> event.side().equals("PLAYER")
                && event.lane() == 0 && java.util.Set.of("FALLEN", "RECALL").contains(event.type())));
        }
        mvc.perform(delete("/decks/{id}", id).with(user(username)).with(csrf())).andExpect(redirectedUrl("/decks"));
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM deck_cards WHERE deck_id = ?", Integer.class, id));
        assertEquals(6, collection.countByAccountUsername(username));
    }

    @Test void fullDeckOfThirtyPersistsAndEntersSizeMatchedArena() throws Exception {
        String name="full_"+UUID.randomUUID().toString().substring(0,8);
        var account=users.save(new ba.unze.battlecards.model.UserAccount(name,"hash","USER"));
        var catalogue=cards.findActive();
        var selected=new java.util.ArrayList<>(catalogue.stream().filter(c->!c.isSupport()).limit(22).toList());
        selected.addAll(catalogue.stream().filter(c->c.isSupport() && ((c.getArtIndex() >= 84 && c.getArtIndex() <= 87) || (c.getArtIndex() >= 92 && c.getArtIndex() <= 95))).toList());
        assertEquals(30,selected.size());
        for(var card:selected) collection.save(new ba.unze.battlecards.model.UserCard(account,card));
        var create=post("/decks").with(user(name)).with(csrf()).param("name","Full arsenal");
        for(var card:selected)create.param("counts["+card.getId()+"]","1");
        mvc.perform(create).andExpect(redirectedUrl("/decks"));
        Long id=jdbc.queryForObject("SELECT id FROM decks WHERE account_id=?",Long.class,account.getId());
        assertEquals(30,jdbc.queryForObject("SELECT sum(quantity) FROM deck_cards WHERE deck_id=?",Integer.class,id));
        mvc.perform(get("/decks").with(user(name))).andExpect(status().isOk())
            .andExpect(content().string(containsString("Full deck")));
        var session=new MockHttpSession();
        mvc.perform(post("/skirmish/arena/start").with(user(name)).session(session).with(csrf())
            .param("deckId",id.toString()).param("rival","EMBER")).andExpect(redirectedUrl("/skirmish/arena"));
        var response=mvc.perform(get("/skirmish/arena").with(user(name)).session(session))
            .andExpect(status().isOk()).andExpect(content().string(containsString("Redraw opening hand"))).andReturn();
        var v=(ba.unze.battlecards.service.ArenaMatch.View)response.getModelAndView().getModel().get("match");
        assertEquals(26,v.playerDeck());
        assertEquals(26,v.rivalDeck());
        var extra=catalogue.stream().filter(c->!selected.contains(c)).findFirst().orElseThrow();
        collection.save(new ba.unze.battlecards.model.UserCard(account,extra));
        var oversized=post("/decks").with(user(name)).with(csrf()).param("name","Oversized");
        for(var card:selected)oversized.param("counts["+card.getId()+"]","1");
        oversized.param("counts["+extra.getId()+"]","1");
        mvc.perform(oversized).andExpect(status().isOk()).andExpect(model().attributeHasErrors("form"));
    }

    @Test void supportCardsAreCollectibleAndPersistInMixedDecks() throws Exception {
        var catalogue = cards.findActive();
        var supports = catalogue.stream().filter(ba.unze.battlecards.model.Card::isSupport).toList();
        assertEquals(24,supports.size());
        var pool = new ba.unze.battlecards.service.BoosterDraw("7000,1700,800,300,165,35").pool(PackCover.EMBER,catalogue);
        var rng = new java.util.Random(11);
        var pulled = new java.util.HashSet<ba.unze.battlecards.model.ArenaTactic>();
        for(int i=0;i<8000;i++) pool.draw(rng,5).stream().filter(ba.unze.battlecards.model.Card::isSupport)
            .forEach(c->pulled.add(c.getTactic()));
        assertEquals(24,pulled.size());
        mvc.perform(get("/cards").with(user("admin").roles("ADMIN")).param("type","MAGIC"))
            .andExpect(status().isOk()).andExpect(model().attribute("cards",org.hamcrest.Matchers.hasSize(12)))
            .andExpect(content().string(containsString("Forged Momentum")));
        mvc.perform(get("/cards").with(user("admin").roles("ADMIN")).param("type","TRAP"))
            .andExpect(status().isOk()).andExpect(model().attribute("cards",org.hamcrest.Matchers.hasSize(12)))
            .andExpect(content().string(containsString("Canopy Sanctuary")));
        String name = "arcane_" + UUID.randomUUID().toString().substring(0,8);
        var account = users.save(new ba.unze.battlecards.model.UserAccount(name,"hash","USER"));
        var selected = new java.util.ArrayList<>(catalogue.stream().filter(c->!c.isSupport() && c.getRank()<=2).limit(4).toList());
        selected.addAll(supports.stream().filter(c->java.util.List.of("WAR_CHANT","AEGIS_SEAL","SNARE_RUNE","MIRROR_WARD").contains(c.getTactic().name())).toList());
        for(var card:selected) collection.save(new ba.unze.battlecards.model.UserCard(account,card));
        mvc.perform(get("/decks/new").with(user(name))).andExpect(status().isOk()).andExpect(content().string(containsString("War Chant")));
        var create=post("/decks").with(user(name)).with(csrf()).param("name","Arcane test");
        for(var card:selected)create.param("counts["+card.getId()+"]","1");
        mvc.perform(create).andExpect(redirectedUrl("/decks"));
        Long id=jdbc.queryForObject("SELECT id FROM decks WHERE account_id=?",Long.class,account.getId());
        assertEquals(4,jdbc.queryForObject("SELECT count(*) FROM deck_cards d JOIN cards c ON c.id=d.card_id WHERE d.deck_id=? AND c.tactic_key IS NOT NULL",Integer.class,id));
        var session=new MockHttpSession();
        mvc.perform(post("/skirmish/arena/start").with(user(name)).session(session).with(csrf()).param("deckId",id.toString()).param("rival","EMBER")).andExpect(redirectedUrl("/skirmish/arena"));
        var response=mvc.perform(get("/skirmish/arena").with(user(name)).session(session)).andExpect(status().isOk()).andReturn();
        var v=(ba.unze.battlecards.service.ArenaMatch.View) response.getModelAndView().getModel().get("match");
        if(v.tactics().isEmpty()){
            mvc.perform(post("/skirmish/arena/action").with(user(name)).session(session).with(csrf()).param("matchId",v.matchId()).param("revision",Long.toString(v.revision())).param("action","END_TURN")).andExpect(redirectedUrl("/skirmish/arena"));
            v=(ba.unze.battlecards.service.ArenaMatch.View)mvc.perform(get("/skirmish/arena").with(user(name)).session(session)).andExpect(status().isOk()).andReturn().getModelAndView().getModel().get("match");
        }
        var chosen=v.tactics().getFirst();
        mvc.perform(post("/skirmish/arena/action").with(user(name)).session(session).with(csrf()).param("matchId",v.matchId()).param("revision",Long.toString(v.revision())).param("action","TACTIC").param("lane","2").param("handIndex",Integer.toString(chosen.index())))
            .andExpect(redirectedUrl("/skirmish/arena"));
        v=(ba.unze.battlecards.service.ArenaMatch.View)mvc.perform(get("/skirmish/arena").with(user(name)).session(session)).andExpect(status().isOk()).andReturn().getModelAndView().getModel().get("match");
        assertEquals(chosen.card().getId(),v.playerSupport().get(2).card().getId());
        mvc.perform(post("/skirmish/arena/action").with(user(name)).session(session).with(csrf()).param("matchId",v.matchId()).param("revision",Long.toString(v.revision())).param("action","UNDO")).andExpect(redirectedUrl("/skirmish/arena"));
        v=(ba.unze.battlecards.service.ArenaMatch.View)mvc.perform(get("/skirmish/arena").with(user(name)).session(session)).andExpect(status().isOk()).andReturn().getModelAndView().getModel().get("match");
        assertTrue(v.playerSupport().get(2).isEmpty());
        assertTrue(v.hand().stream().anyMatch(c->c.getId().equals(chosen.card().getId())));
    }

    @Test void seededCatalogueBattleSimulationAcrossElementsAndDifficulties() {
        var catalogue = cards.findActive();
        var elements = java.util.List.of("ember", "tide", "hollow", "ironwood");
        for (var difficulty : ba.unze.battlecards.model.ArenaDifficulty.values()) {
            var totals = new java.util.EnumMap<ba.unze.battlecards.model.ArenaOutcome, Integer>(ba.unze.battlecards.model.ArenaOutcome.class);
            int rounds = 0;
            for (int faction = 0; faction < elements.size(); faction++) {
                for (int seed = 0; seed < 5; seed++) {
                    var rng = new java.util.Random(100 * faction + seed);
                    var own = new java.util.ArrayList<>(catalogue.stream().filter(c -> elements.contains(c.getElementFamilyKey())).toList());
                    // Use a mixed player deck and a thematic rival deck, both with real catalogue cards.
                    java.util.Collections.shuffle(own, rng);
                    String element = elements.get(faction);
                    var enemy = new java.util.ArrayList<>(catalogue.stream().filter(c -> c.getElementFamilyKey().equals(element)).toList());
                    java.util.Collections.shuffle(enemy, rng);
                    var m = new ba.unze.battlecards.service.ArenaMatch(1, "Mixed deck", own.subList(0, 10), element,
                        enemy.subList(0, 10), difficulty, ba.unze.battlecards.config.ArenaRules.defaults(), rng);
                    for (int action = 0; action < 300 && m.view().isActive(); action++) {
                        var v = m.view();
                        var stance = ba.unze.battlecards.service.ArenaMatch.Stance.STRIKE;
                        if (v.canDeploy()) {
                            int selected = -1;
                            for (int i = 0; i < v.hand().size(); i++) {
                                if (v.summons().get(i).playable() && (selected < 0 || v.hand().get(i).getAttack() > v.hand().get(selected).getAttack())) selected = i;
                            }
                            int lane = v.summons().get(selected).zones().getFirst();
                            m.act(v.matchId(), v.revision(), ba.unze.battlecards.service.ArenaMatch.Action.DEPLOY, lane, -1, selected, stance);
                        } else {
                            var best = v.previews().stream().filter(a -> !a.sourceFalls() && (a.targetFalls() || a.damageToDefender() > 0))
                                .max(java.util.Comparator.comparingInt(a -> a.damageToDefender() + (a.targetFalls() ? 500 : 0))).orElse(null);
                            if (best == null) m.act(v.matchId(), v.revision(), ba.unze.battlecards.service.ArenaMatch.Action.END_TURN, -1, -1, -1, stance);
                            else m.act(v.matchId(), v.revision(), ba.unze.battlecards.service.ArenaMatch.Action.STRIKE, best.lane(), best.target(), -1, stance);
                        }
                    }
                    assertNotNull(m.completion(), "Simulation must terminate: " + difficulty + " " + element);
                    totals.merge(m.completion().outcome(), 1, Integer::sum);
                    rounds += m.completion().rounds();
                }
            }
            System.out.println("Arena catalogue simulation " + difficulty + ": " + totals + ", mean rounds " + rounds / 20.0);
        }
    }
    @Autowired ba.unze.battlecards.service.ArenaHistoryService arenaHistory;

    @Test void arenaRewardsAreCappedIdempotentAndHistoryIsPrivate() throws Exception {
        String username = "history_" + UUID.randomUUID().toString().substring(0, 8);
        var account = users.save(new ba.unze.battlecards.model.UserAccount(username, "hash", "USER"));
        int before = account.getCoins();
        var difficulty = ba.unze.battlecards.model.ArenaDifficulty.NORMAL;
        var outcome = ba.unze.battlecards.model.ArenaOutcome.VICTORY;
        UUID first = null;
        for (int i = 0; i < 6; i++) {
            UUID id = UUID.randomUUID();
            var completion = new ba.unze.battlecards.service.ArenaMatch.Completion(id, 987L, "History deck", "Tide",
                difficulty, outcome, 6000, 3500, 0, 7, 50, 4, 6, java.time.Instant.now(), "Core depleted");
            var recorded = arenaHistory.complete(username, completion);
            assertEquals(i < 5 ? 55 : 0, recorded.getReward());
            assertEquals(recorded.getReward(), arenaHistory.complete(username, completion).getReward());
            if (i == 0) first = id;
        }
        assertEquals(before + 275, users.findByUsername(username).orElseThrow().getCoins());
        assertEquals(0, arenaHistory.remainingToday(username));
        assertEquals(6, arenaHistory.statistics(username).wins());
        assertEquals(275, arenaHistory.statistics(username).coins());
        mvc.perform(get("/skirmish/arena/history").with(user(username)).param("outcome", "VICTORY").param("difficulty", "NORMAL"))
            .andExpect(status().isOk()).andExpect(content().string(containsString("History deck")));
        mvc.perform(get("/skirmish/arena/history/{id}", first).with(user(username)))
            .andExpect(status().isOk()).andExpect(content().string(containsString("History deck")));
        mvc.perform(get("/skirmish/arena/history/{id}", first).with(user("admin").roles("ADMIN"))).andExpect(status().isNotFound());
    }
    @Test void invalidAdminInputsAndRequestsAreRejected() throws Exception {
        long before = cards.count();
        mvc.perform(post("/admin/cards").with(user("admin").roles("ADMIN")).with(csrf())
                .param("name", "Invalid card").param("element", "Fire")
                .param("description", "Test").param("attack", "3501"))
            .andExpect(status().isOk())
            .andExpect(model().attributeHasFieldErrors("form", "rarity", "attack", "defense", "artIndex"));
        assertEquals(before, cards.count());
        mvc.perform(get("/cards").with(user("admin").roles("ADMIN")).param("p", "invalid"))
            .andExpect(status().isBadRequest()).andExpect(view().name("error"));
        mvc.perform(get("/admin/cards/{id}/edit", Long.MAX_VALUE).with(user("admin").roles("ADMIN")))
            .andExpect(status().isNotFound()).andExpect(view().name("error"));
        assertThrows(org.springframework.dao.DataIntegrityViolationException.class, () -> jdbc.update(
            "UPDATE cards SET attack = -1 WHERE id = (SELECT min(id) FROM cards)"));
    }

    @Test void paginationAndStableIdentitySurviveAdminEdits() throws Exception {
        var original = cards.findActiveByDesignIndexIn(java.util.List.of(20)).getFirst();
        try {
            mvc.perform(put("/admin/cards/{id}", original.getId()).with(user("admin").roles("ADMIN")).with(csrf())
                .param("name", "Renamed Sunvault").param("element", original.getElement())
                .param("rarity", original.getRarity().name()).param("attack", String.valueOf(original.getAttack()))
                .param("defense", String.valueOf(original.getDefense())).param("description", original.getDescription())
                .param("artIndex", "19")).andExpect(redirectedUrl("/admin"));
            var edited = cards.findById(original.getId()).orElseThrow();
            assertEquals(20, edited.getDesignIndex());
            assertEquals(original.getEffect(), edited.getEffect());
            assertEquals(original.getRank(), edited.getRank());
            assertEquals(PackCover.EMBER.weight(original), PackCover.EMBER.weight(edited));
            mvc.perform(get("/cards").with(user("admin").roles("ADMIN")).param("p", "1"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("cards", org.hamcrest.Matchers.hasSize(24)))
                .andExpect(model().attribute("cardPage", org.hamcrest.Matchers.hasProperty("number", org.hamcrest.Matchers.is(1))))
                .andExpect(content().string(containsString("aria-current=\"page\">2</span>")));
        } finally {
            jdbc.update("UPDATE cards SET name = ?, art_index = ? WHERE id = ?",
                original.getName(), original.getArtIndex(), original.getId());
        }
    }

    @Test void rememberedSessionCanSaveAndRemoveAnAvatar() throws Exception {
        String username = "profile_" + UUID.randomUUID().toString().substring(0, 8);
        mvc.perform(post("/register").with(csrf()).param("username", username).param("password", "Testing123!"))
            .andExpect(redirectedUrl("/login?registered"));

        var rememberCookie = mvc.perform(post("/login").with(csrf()).param("username", username)
                .param("password", "Testing123!").param("remember-me", "true"))
            .andExpect(redirectedUrl("/"))
            .andExpect(cookie().httpOnly("remember-me", true))
            .andReturn().getResponse().getCookie("remember-me");
        assertNotNull(rememberCookie);
        assertEquals(30 * 24 * 60 * 60, rememberCookie.getMaxAge());

        // This request has only the persistent cookie, as after reopening the browser.
        var remembered = mvc.perform(get("/profile").cookie(rememberCookie))
            .andExpect(status().isOk())
            .andExpect(content().string(containsString(username)))
            .andReturn();
        var session = (MockHttpSession) remembered.getRequest().getSession(false);
        var renewedCookie = remembered.getResponse().getCookie("remember-me");
        assertNotNull(session);
        assertNotNull(renewedCookie);

        var source = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(320, 240, BufferedImage.TYPE_INT_RGB), "PNG", source);
        mvc.perform(post("/profile/avatar").session(session).contentType("image/png").content(source.toByteArray()))
            .andExpect(status().isForbidden());
        mvc.perform(post("/profile/avatar").session(session).with(csrf().asHeader())
                .contentType("image/png").content("invalid image"))
            .andExpect(status().isBadRequest());
        mvc.perform(post("/profile/avatar").session(session).with(csrf().asHeader())
                .contentType("image/png").content(source.toByteArray()))
            .andExpect(status().isNoContent());

        var saved = mvc.perform(get("/profile/avatar").session(session))
            .andExpect(status().isOk())
            .andExpect(content().contentType("image/jpeg"))
            .andExpect(header().string("Cache-Control", containsString("no-store")))
            .andReturn().getResponse().getContentAsByteArray();
        BufferedImage avatar = ImageIO.read(new ByteArrayInputStream(saved));
        assertEquals(192, avatar.getWidth());
        assertEquals(192, avatar.getHeight());

        // The browser uploads precisely the selected square, which must retain its framing.
        BufferedImage crop = new BufferedImage(512, 512, BufferedImage.TYPE_INT_RGB);
        var graphics = crop.createGraphics();
        graphics.setColor(java.awt.Color.RED);
        graphics.fillRect(0, 0, 256, 512);
        graphics.setColor(java.awt.Color.BLUE);
        graphics.fillRect(256, 0, 256, 512);
        graphics.dispose();
        var croppedJpeg = new ByteArrayOutputStream();
        ImageIO.write(crop, "JPEG", croppedJpeg);
        mvc.perform(post("/profile/avatar").session(session).with(csrf().asHeader())
                .contentType("image/jpeg").content(croppedJpeg.toByteArray()))
            .andExpect(status().isNoContent());
        byte[] storedCrop = mvc.perform(get("/profile/avatar").session(session)).andExpect(status().isOk())
            .andReturn().getResponse().getContentAsByteArray();
        BufferedImage selected = ImageIO.read(new ByteArrayInputStream(storedCrop));
        assertEquals(192, selected.getWidth());
        assertTrue(new java.awt.Color(selected.getRGB(40, 96)).getRed() > 200);
        assertTrue(new java.awt.Color(selected.getRGB(150, 96)).getBlue() > 200);
        mvc.perform(get("/profile/avatar").with(user("admin").roles("ADMIN"))).andExpect(status().isNotFound());

        mvc.perform(post("/profile/avatar/remove").session(session).with(csrf())).andExpect(redirectedUrl("/profile/settings"));
        mvc.perform(get("/profile/avatar").session(session)).andExpect(status().isNotFound());
        mvc.perform(post("/logout").session(session).cookie(renewedCookie).with(csrf()))
            .andExpect(redirectedUrl("/login?logout"))
            .andExpect(cookie().maxAge("remember-me", 0));
        mvc.perform(get("/profile").cookie(renewedCookie)).andExpect(status().is3xxRedirection());
    }

    @Test void shopSoundAssetsArePlayable() throws Exception {
        var names = new java.util.ArrayList<>(java.util.List.of(
            "packs/tear", "packs/separate", "packs/shimmer", "cards/stack", "cards/place",
            "coins/movement", "coins/settle", "interface/confirm", "rarity/common", "rarity/rare",
            "rarity/super-rare", "rarity/ultra-rare", "rarity/secret-rare", "rarity/ultimate-rare",
            "rarity/astral-rare"));
        for (int i = 1; i <= 3; i++) {
            names.add("packs/rustle-" + i);
            names.add("cards/slide-" + i);
            names.add("cards/flip-" + i);
        }
        for (int i = 1; i <= 4; i++) names.add("coins/contact-" + i);
        for (String name : names) {
            byte[] bytes = mvc.perform(get("/audio/shop-v2/" + name + ".wav").with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
            try (var clip = javax.sound.sampled.AudioSystem.getAudioInputStream(new ByteArrayInputStream(bytes))) {
                assertEquals(32000f, clip.getFormat().getSampleRate(), name);
                assertEquals(2, clip.getFormat().getChannels(), name);
                assertTrue(clip.getFrameLength() > 0, name);
            }
        }
    }

    @Test void fullUserAndAdminWorkflow() throws Exception {
        String username="test_"+UUID.randomUUID().toString().substring(0,8);
        mvc.perform(get("/")).andExpect(status().is3xxRedirection());
        mvc.perform(post("/register").with(csrf()).param("username",username).param("password","Testing123!"))
            .andExpect(redirectedUrl("/login?registered"));
        mvc.perform(post("/login").with(csrf()).param("username",username).param("password","Testing123!"))
            .andExpect(redirectedUrl("/"));
        mvc.perform(get("/").with(user(username))).andExpect(status().isOk());
        mvc.perform(get("/cards").with(user(username))).andExpect(status().isOk())
            .andExpect(model().attribute("cards", org.hamcrest.Matchers.hasSize(24)));
        mvc.perform(get("/cards").with(user(username)).param("q", "Starfall Nautilus")).andExpect(status().isOk())
            .andExpect(content().string(containsString("Starfall Nautilus")));
        var shopPage = mvc.perform(get("/packs").with(user(username))).andExpect(status().isOk())
            .andExpect(content().string(containsString("shop-grid-core")))
            .andExpect(content().string(containsString("shop-grid-expansion")))
            .andExpect(content().string(containsString("data-pool-search")))
            .andExpect(content().string(containsString("Premium slot odds")))
            .andExpect(content().string(containsString("data-pack-purchase")))
            .andExpect(content().string(containsString("currency-coin")))
            .andExpect(content().string(containsString("booster-back")))
            .andExpect(content().string(containsString("booster-edge-right")))
            .andExpect(content().string(containsString("--card-count:")))
            .andReturn();
        var corePacks = (java.util.List<?>) shopPage.getModelAndView().getModel().get("firstEditionPacks");
        var expansionPacks = (java.util.List<?>) shopPage.getModelAndView().getModel().get("expansionPacks");
        assertTrue(corePacks.stream().allMatch(pack -> !((ba.unze.battlecards.model.Pack) pack).getCover().isExpansion()));
        assertTrue(expansionPacks.stream().allMatch(pack -> ((ba.unze.battlecards.model.Pack) pack).getCover().isExpansion()));
        assertEquals(packs.findActive().size(), corePacks.size() + expansionPacks.size());
        assertEquals(500, users.findByUsername(username).orElseThrow().getCoins());
        mvc.perform(post("/packs/daily-coins").with(user(username)).with(csrf())).andExpect(redirectedUrl("/packs"));
        mvc.perform(post("/packs/daily-coins").with(user(username)).with(csrf())).andExpect(redirectedUrl("/packs"));
        assertEquals(1000, users.findByUsername(username).orElseThrow().getCoins());
        var pack=packs.findAll().getFirst();
        String purchaseKey = UUID.randomUUID().toString();
        var purchase = mvc.perform(post("/packs/{id}/open",pack.getId()).with(user(username)).with(csrf()).param("purchaseKey", purchaseKey))
            .andExpect(redirectedUrl("/packs")).andReturn();
        var opening = (CollectionService.OpeningResult) purchase.getFlashMap().get("opening");
        mvc.perform(get("/packs").with(user(username)).flashAttrs(purchase.getFlashMap()))
            .andExpect(status().isOk())
            .andExpect(content().string(containsString("New to collection")))
            .andExpect(content().string(containsString("opening-mouth")))
            .andExpect(content().string(containsString("stack-paper")));
        mvc.perform(post("/packs/{id}/open",pack.getId()).with(user(username)).with(csrf()).param("purchaseKey", purchaseKey))
            .andExpect(redirectedUrl("/packs")).andExpect(flash().attributeExists("error"));
        int rewards = opening.rewards().stream().mapToInt(CollectionMilestone::getCoins).sum();
        assertEquals(1000-pack.getPrice()+rewards,users.findByUsername(username).orElseThrow().getCoins());
        assertEquals(pack.getCardCount(),collection.findCollection(username).stream().mapToInt(x->x.getQuantity()).sum());
        assertEquals(1,openings.findByAccountUsernameOrderByOpenedAtDesc(username).size());
        var storedOpening = openings.findByAccountUsernameOrderByOpenedAtDesc(username).getFirst();
        assertEquals(pack.getCardCount(), jdbc.queryForObject(
            "SELECT count(*) FROM pack_opening_items WHERE opening_id = ?", Integer.class, storedOpening.getId()));
        assertNull(storedOpening.getDrawnCards());
        mvc.perform(get("/collection").with(user(username))).andExpect(status().isOk());
        mvc.perform(get("/history").with(user(username))).andExpect(status().isOk());
        mvc.perform(get("/admin").with(user(username))).andExpect(status().isForbidden());
        mvc.perform(get("/admin").with(user("admin").roles("ADMIN"))).andExpect(status().isOk());
        mvc.perform(get("/admin/cards/new").with(user("admin").roles("ADMIN"))).andExpect(status().isOk());
        String cardName="Integration "+UUID.randomUUID().toString().substring(0,8);
        mvc.perform(post("/admin/cards").with(user("admin").roles("ADMIN")).with(csrf())
            .param("name",cardName).param("element","Test").param("rarity","COMMON").param("attack","10").param("defense","20").param("description","Testing card").param("artIndex","75"))
            .andExpect(redirectedUrl("/admin"));
        var card=cards.findAll().stream().filter(c->c.getName().equals(cardName)).findFirst().orElseThrow();
        assertEquals(75, card.getArtIndex());
        mvc.perform(put("/admin/cards/{id}",card.getId()).with(user("admin").roles("ADMIN")).with(csrf())
            .param("name",cardName).param("element","Test").param("rarity","RARE").param("attack","22").param("defense","20").param("description","Updated testing card").param("artIndex","1"))
            .andExpect(redirectedUrl("/admin"));
        assertEquals(22,cards.findById(card.getId()).orElseThrow().getAttack());
        mvc.perform(delete("/admin/cards/{id}",card.getId()).with(user("admin").roles("ADMIN")).with(csrf())).andExpect(redirectedUrl("/admin"));
        assertTrue(cards.findById(card.getId()).isEmpty());
    }
}
