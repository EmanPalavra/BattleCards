package ba.unze.battlecards.config;

import ba.unze.battlecards.model.MonsterDesign;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

final class MonsterBalance {
    private MonsterBalance() {}

    static void apply(JdbcTemplate jdbc) {
        jdbc.execute("""
            CREATE TABLE IF NOT EXISTS monster_balance_v1_backup (
                card_id bigint PRIMARY KEY,
                card_name varchar(80) NOT NULL,
                art_index integer NOT NULL,
                old_attack integer NOT NULL,
                old_defense integer NOT NULL,
                new_attack integer NOT NULL,
                new_defense integer NOT NULL
            )
            """);
        var rows = MonsterDesign.inventory().stream().map(design -> new Object[]{
            design.attack(), design.defense(), design.artIndex(), design.name()
        }).toList();
        jdbc.batchUpdate("""
            WITH saved AS (
                INSERT INTO monster_balance_v1_backup
                    (card_id, card_name, art_index, old_attack, old_defense, new_attack, new_defense)
                SELECT id, name, art_index, attack, defense, ?, ?
                FROM cards WHERE art_index = ? AND name = ?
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
    }

    private static boolean isTideArt(int index) {
        return (index >= 21 && index <= 35) || index == 67 || index == 71 || index == 75;
    }

    private static void refine(JdbcTemplate jdbc, List<Object[]> rows, String backupTable, String elements) {
        jdbc.execute("""
            CREATE TABLE IF NOT EXISTS %s
            (LIKE monster_balance_v1_backup INCLUDING ALL)
            """.formatted(backupTable));
        jdbc.batchUpdate("""
            WITH desired(attack, defense, art_index, name) AS (
                VALUES (CAST(? AS integer), CAST(? AS integer), CAST(? AS integer), CAST(? AS varchar))
            ), saved AS (
                INSERT INTO %s
                    (card_id, card_name, art_index, old_attack, old_defense, new_attack, new_defense)
                SELECT card.id, card.name, card.art_index, card.attack, card.defense, desired.attack, desired.defense
                FROM cards AS card
                JOIN desired ON desired.art_index = card.art_index AND desired.name = card.name
                JOIN monster_balance_v1_backup AS v1
                  ON v1.card_id = card.id AND v1.card_name = card.name AND v1.art_index = card.art_index
                WHERE lower(btrim(card.element)) IN (%s)
                  AND card.art_index >= 6 AND card.retired IS NOT TRUE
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
