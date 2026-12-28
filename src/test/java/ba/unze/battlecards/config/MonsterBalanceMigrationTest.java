package ba.unze.battlecards.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.test.context.ActiveProfiles;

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
        assertEquals(18, jdbc.queryForObject("""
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
        assertEquals(18, jdbc.queryForObject("""
            SELECT count(*) FROM cards
            WHERE element = 'Tide' AND art_index >= 6 AND retired IS NOT TRUE AND tactic_key IS NULL
              AND mod(attack, 50) = 0 AND mod(defense, 50) = 0
            """, Integer.class));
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
