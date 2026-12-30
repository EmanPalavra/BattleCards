package ba.unze.battlecards.config;

import ba.unze.battlecards.model.MonsterDesign;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

final class MonsterBalance {
    private MonsterBalance() {}

    static void apply(JdbcTemplate jdbc) {
        // Back up each original once before applying its balance; renamed cards retain their identity.
        var rows = MonsterDesign.legacyInventory().stream().map(design -> new Object[]{
            design.attack(), design.defense(), design.artIndex()
        }).toList();
        jdbc.batchUpdate("""
            WITH saved AS (
                INSERT INTO monster_balance_v1_backup
                    (card_id, card_name, art_index, old_attack, old_defense, new_attack, new_defense)
                SELECT id, name, art_index, attack, defense, ?, ?
                FROM cards WHERE design_index = ?
                FOR UPDATE
                ON CONFLICT (card_id) DO NOTHING
                RETURNING card_id, new_attack, new_defense
            )
            UPDATE cards SET attack = saved.new_attack, defense = saved.new_defense
            FROM saved WHERE cards.id = saved.card_id
            """, rows);
        refine(jdbc, rows, "ember_balance_v2_backup", "'ember', 'fire'");
        var tide = rows.stream().filter(row -> isTideArt((int) row[2])).toList();
        refine(jdbc, tide, "tide_balance_v2_backup", "'tide', 'ice', 'water'");
        applyArenaV3(jdbc);
    }

    private static void applyArenaV3(JdbcTemplate jdbc) {
        var rows = MonsterDesign.arenaV3Inventory().stream().map(design -> {
            var prior = MonsterDesign.legacyInventory().get(design.artIndex());
            return new Object[]{ design.attack(), design.defense(), design.artIndex(), prior.attack(), prior.defense() };
        }).toList();
        // Preserve administrator overrides and retired cards; keep a one-time audit of automatic changes.
        jdbc.batchUpdate("""
            WITH desired(attack, defense, design_index, prior_attack, prior_defense) AS (
                VALUES (CAST(? AS integer), CAST(? AS integer), CAST(? AS integer), CAST(? AS integer), CAST(? AS integer))
            ), saved AS (
                INSERT INTO arena_balance_v3_backup
                    (card_id, card_name, art_index, old_attack, old_defense, new_attack, new_defense)
                SELECT c.id, c.name, c.art_index, c.attack, c.defense, d.attack, d.defense
                FROM cards c JOIN desired d ON c.design_index = d.design_index
                WHERE c.retired IS NOT TRUE AND (c.attack, c.defense) = (d.prior_attack, d.prior_defense)
                   AND (c.attack, c.defense) <> (d.attack, d.defense)
                FOR UPDATE OF c
                ON CONFLICT (card_id) DO NOTHING
                RETURNING card_id, new_attack, new_defense
            )
            UPDATE cards SET attack = saved.new_attack, defense = saved.new_defense
            FROM saved WHERE cards.id = saved.card_id
            """, rows);
    }

    private static boolean isTideArt(int index) {
        return (index >= 21 && index <= 35) || index == 67 || index == 71 || index == 75;
    }

    private static void refine(JdbcTemplate jdbc, List<Object[]> rows, String backupTable, String elements) {
        // Only upgrade stats that still match the prior balance, preserving administrator overrides.
        jdbc.batchUpdate("""
            WITH desired(attack, defense, design_index) AS (
                VALUES (CAST(? AS integer), CAST(? AS integer), CAST(? AS integer))
            ), saved AS (
                INSERT INTO %s
                    (card_id, card_name, art_index, old_attack, old_defense, new_attack, new_defense)
                SELECT card.id, card.name, card.art_index, card.attack, card.defense, desired.attack, desired.defense
                FROM cards AS card
                JOIN desired ON desired.design_index = card.design_index
                JOIN monster_balance_v1_backup AS v1
                  ON v1.card_id = card.id
                WHERE lower(btrim(card.element)) IN (%s)
                  AND card.design_index >= 6 AND card.retired IS NOT TRUE
                  AND (card.attack, card.defense) = (v1.new_attack, v1.new_defense)
                  AND (card.attack, card.defense) <> (desired.attack, desired.defense)
                FOR UPDATE OF card
                ON CONFLICT (card_id) DO NOTHING
                RETURNING card_id, new_attack, new_defense
            )
            UPDATE cards SET attack = saved.new_attack, defense = saved.new_defense
            FROM saved WHERE cards.id = saved.card_id
            """.formatted(backupTable, elements), rows);
    }
}
