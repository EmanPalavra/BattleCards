package ba.unze.battlecards.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.core.io.ClassPathResource;
import java.nio.charset.StandardCharsets;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named = "BATTLECARDS_RUN_IT", matches = "true")
@Transactional
class MonsterBalanceMigrationTest {
    @Autowired JdbcTemplate jdbc;

    @Test void upgradesVersionOneStatsOnceAndRetainsCustomizedCards() {
        long wyrm = priorVersion("Sunvault Wyrm", 2500, 1510, 2500, 1510);
        long oracle = priorVersion("Ashglass Oracle", 1370, 1570, 1400, 1590);
        long tide = priorVersion("Moonwell Sovereign", 1730, 2120, 1800, 2150);
        jdbc.update("UPDATE cards SET element = 'Fire' WHERE id = ?", wyrm);

        MonsterBalance.apply(jdbc);

        assertStats(wyrm, 2450, 1550);
        assertStats(oracle, 1400, 1590);
        assertStats(tide, 1800, 2150);
        assertEquals(1510, jdbc.queryForObject("SELECT old_defense FROM ember_balance_v2_backup WHERE card_id = ?",
            Integer.class, wyrm));

        jdbc.update("UPDATE cards SET attack = 2500, defense = 1510 WHERE id = ?", wyrm);
        MonsterBalance.apply(jdbc);
        assertStats(wyrm, 2500, 1510);
    }

    @Test void activeEmberStatsAreSeededInFifties() {
        assertEquals(28, jdbc.queryForObject("""
            SELECT count(*) FROM cards
            WHERE element = 'Ember' AND art_index >= 6 AND retired IS NOT TRUE AND tactic_key IS NULL
              AND mod(attack, 50) = 0 AND mod(defense, 50) = 0
            """, Integer.class));
    }

    @Test void tideUpgradeBacksUpExistingStatsAndPreservesCustomizedAndRetiredCards() {
        long sentry = priorVersion("Floodgate Sentry", 1260, 2070, 1260, 2070);
        long starfall = priorVersion("Starfall Nautilus", 2160, 2340, 2200, 2350);
        long finch = priorVersion("Salt Finch", 940, 670, 940, 670);
        jdbc.update("UPDATE cards SET element = '  Water ' WHERE id = ?", sentry);
        jdbc.update("UPDATE cards SET retired = true WHERE id = ?", finch);

        MonsterBalance.apply(jdbc);

        assertStats(sentry, 1200, 2100);
        assertStats(starfall, 2200, 2350);
        assertStats(finch, 940, 670);
        assertEquals("1260/2070/1200/2100", jdbc.queryForObject("""
            SELECT old_attack || '/' || old_defense || '/' || new_attack || '/' || new_defense
            FROM tide_balance_v2_backup WHERE card_id = ?
            """, String.class, sentry));
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM tide_balance_v2_backup WHERE card_id IN (?, ?)",
            Integer.class, starfall, finch));

        jdbc.update("UPDATE cards SET attack = 1260, defense = 2070 WHERE id = ?", sentry);
        MonsterBalance.apply(jdbc);
        assertStats(sentry, 1260, 2070);
    }

    @Test void activeTideStatsAreSeededInFifties() {
        assertEquals(28, jdbc.queryForObject("""
            SELECT count(*) FROM cards
            WHERE element = 'Tide' AND art_index >= 6 AND retired IS NOT TRUE AND tactic_key IS NULL
              AND mod(attack, 50) = 0 AND mod(defense, 50) = 0
            """, Integer.class));
    }

    @Test void v3OnlyUpdatesUnmodifiedStableIdentitiesAndRecordsThePreviousStats() {
        long wyrm = priorVersion("Sunvault Wyrm", 2450, 1550, 2450, 1550);
        long oracle = priorVersion("Ashglass Oracle", 1400, 1650, 1425, 1660);
        long finch = priorVersion("Salt Finch", 950, 650, 950, 650);
        jdbc.update("DELETE FROM arena_balance_v3_backup WHERE card_id IN (?, ?, ?)", wyrm, oracle, finch);
        jdbc.update("UPDATE cards SET name = 'Renamed Sunvault' WHERE id = ?", wyrm);
        jdbc.update("UPDATE cards SET retired = true WHERE id = ?", finch);

        MonsterBalance.apply(jdbc);

        assertStats(wyrm, 2150, 1450);
        assertStats(oracle, 1425, 1660);
        assertStats(finch, 950, 650);
        assertEquals("2450/1550/2150/1450", jdbc.queryForObject("""
            SELECT old_attack || '/' || old_defense || '/' || new_attack || '/' || new_defense
            FROM arena_balance_v3_backup WHERE card_id = ?
            """, String.class, wyrm));
        jdbc.update("UPDATE cards SET attack = 2450, defense = 1550 WHERE id = ?", wyrm);
        MonsterBalance.apply(jdbc);
        assertStats(wyrm, 2450, 1550);
    }

    @Test void arcaneMigrationPreservesCustomStatsAndRetiredCards() throws IOException {
        long renamed = jdbc.queryForObject("SELECT id FROM cards WHERE design_index = 9", Long.class);
        long customized = jdbc.queryForObject("SELECT id FROM cards WHERE design_index = 10", Long.class);
        long retired = jdbc.queryForObject("SELECT id FROM cards WHERE design_index = 13", Long.class);
        jdbc.update("DELETE FROM arena_balance_v5_backup WHERE card_id IN (?, ?, ?)", renamed, customized, retired);
        jdbc.update("UPDATE cards SET name = 'Renamed Furnace Rat', attack = 1250, defense = 650 WHERE id = ?", renamed);
        jdbc.update("UPDATE cards SET attack = 675, defense = 1300 WHERE id = ?", customized);
        jdbc.update("UPDATE cards SET retired = true, attack = 900, defense = 1600 WHERE id = ?", retired);

        var sql = new ClassPathResource("db/migration/V14__arcane_monster_balance.sql")
            .getContentAsString(StandardCharsets.UTF_8);
        jdbc.execute(sql);

        assertStats(renamed, 1150, 650);
        assertStats(customized, 675, 1300);
        assertStats(retired, 900, 1600);
        assertEquals("1250/650/1150/650", jdbc.queryForObject("""
            SELECT old_attack || '/' || old_defense || '/' || new_attack || '/' || new_defense
            FROM arena_balance_v5_backup WHERE card_id = ?
            """, String.class, renamed));
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM arena_balance_v5_backup WHERE card_id IN (?, ?)",
            Integer.class, customized, retired));
        jdbc.update("UPDATE cards SET attack = 1250 WHERE id = ?", renamed);
        jdbc.execute(sql);
        assertStats(renamed, 1250, 650);
    }

    @Test void freshCatalogueMatchesTacticalDesignAndSupportIsNeutral() {
        var rows = jdbc.queryForList("""
            SELECT design_index, attack, defense FROM cards
            WHERE retired IS NOT TRUE AND tactic_key IS NULL AND design_index BETWEEN 6 AND 75
            ORDER BY design_index
            """);
        assertEquals(70, rows.size());
        for (var row : rows) {
            int index = (Integer) row.get("design_index");
            var design = ba.unze.battlecards.model.MonsterDesign.inventory().get(index);
            assertEquals(design.attack(), row.get("attack"), "ATK of design " + index);
            assertEquals(design.defense(), row.get("defense"), "DEF of design " + index);
        }
        assertEquals(24, jdbc.queryForObject("""
            SELECT count(*) FROM cards WHERE retired IS NOT TRUE AND tactic_key IS NOT NULL AND element = 'Neutral'
            """, Integer.class));
        assertEquals(1, jdbc.queryForObject("""
            SELECT count(*) FROM pg_constraint WHERE conname = 'cards_neutral_support'
            """, Integer.class));
    }

    @Test void tacticalMigrationUsesStableIdentityAndPreservesCustomStatsAndRetiredCards() throws IOException {
        long renamed = jdbc.queryForObject("SELECT id FROM cards WHERE design_index = 9", Long.class);
        long customized = jdbc.queryForObject("SELECT id FROM cards WHERE design_index = 10", Long.class);
        long retired = jdbc.queryForObject("SELECT id FROM cards WHERE design_index = 13", Long.class);
        jdbc.update("DELETE FROM arena_balance_v6_backup WHERE card_id IN (?, ?, ?)", renamed, customized, retired);
        jdbc.update("UPDATE cards SET name = 'Renamed tactical monster', attack = 1150, defense = 650 WHERE id = ?", renamed);
        jdbc.update("UPDATE cards SET attack = 675, defense = 1200 WHERE id = ?", customized);
        jdbc.update("UPDATE cards SET retired = true, attack = 900, defense = 1500 WHERE id = ?", retired);
        String sql = new ClassPathResource("db/migration/V15__tactical_duel_balance.sql")
            .getContentAsString(StandardCharsets.UTF_8);
        jdbc.execute(sql.substring(sql.indexOf("WITH desired")));
        assertStats(renamed, 1200, 650);
        assertStats(customized, 675, 1200);
        assertStats(retired, 900, 1500);
        assertEquals("1150/650/1200/650", jdbc.queryForObject("""
            SELECT old_attack || '/' || old_defense || '/' || new_attack || '/' || new_defense
            FROM arena_balance_v6_backup WHERE card_id = ?
            """, String.class, renamed));
        jdbc.update("UPDATE cards SET attack = 1150 WHERE id = ?", renamed);
        jdbc.execute(sql.substring(sql.indexOf("WITH desired")));
        assertStats(renamed, 1150, 650);
    }
    private long priorVersion(String name, int priorAttack, int priorDefense, int attack, int defense) {
        long id = jdbc.queryForObject("SELECT id FROM cards WHERE name = ?", Long.class, name);
        jdbc.update("DELETE FROM ember_balance_v2_backup WHERE card_id = ?", id);
        jdbc.update("DELETE FROM tide_balance_v2_backup WHERE card_id = ?", id);
        jdbc.update("UPDATE monster_balance_v1_backup SET new_attack = ?, new_defense = ? WHERE card_id = ?",
            priorAttack, priorDefense, id);
        jdbc.update("UPDATE cards SET attack = ?, defense = ? WHERE id = ?", attack, defense, id);
        return id;
    }

    private void assertStats(long id, int attack, int defense) {
        assertEquals(attack + "/" + defense, jdbc.queryForObject(
            "SELECT attack || '/' || defense FROM cards WHERE id = ?", String.class, id));
    }
}
