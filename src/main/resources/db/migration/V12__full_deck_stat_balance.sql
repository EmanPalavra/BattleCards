-- Targeted open-field balancing for Ember/Tide; preserve admin-edited stats.
-- Keep a reversible snapshot of each original design automatically changed.
CREATE TABLE IF NOT EXISTS arena_balance_v4_backup (LIKE arena_balance_v3_backup INCLUDING ALL);

WITH desired(design_index, old_attack, old_defense, new_attack, new_defense) AS (
    VALUES
    (7, 1050, 450, 1150, 450),
    (9, 1150, 650, 1250, 650),
    (15, 1550, 1150, 1650, 1150),
    (19, 1850, 1000, 1950, 1000),
    (22, 1100, 1150, 1000, 1050),
    (23, 1250, 700, 1150, 700),
    (26, 400, 1550, 400, 1450),
    (28, 1600, 1050, 1500, 1050),
    (34, 2350, 1550, 2250, 1500),
    (67, 1200, 550, 1100, 550),
    (71, 1100, 1850, 1000, 1800),
    (75, 2200, 2000, 2100, 1950)
), saved AS (
    INSERT INTO arena_balance_v4_backup
        (card_id, card_name, art_index, old_attack, old_defense, new_attack, new_defense)
    SELECT c.id, c.name, c.art_index, c.attack, c.defense, d.new_attack, d.new_defense
    FROM cards c JOIN desired d ON c.design_index = d.design_index
    WHERE c.retired IS NOT TRUE AND (c.attack, c.defense) = (d.old_attack, d.old_defense)
    ON CONFLICT (card_id) DO NOTHING
    RETURNING card_id, new_attack, new_defense
)
UPDATE cards c SET attack = saved.new_attack, defense = saved.new_defense
FROM saved WHERE c.id = saved.card_id;
