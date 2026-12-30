-- Balance adjustments based on stable design identities; preserve customized values.
CREATE TABLE IF NOT EXISTS arena_balance_v5_backup (LIKE arena_balance_v3_backup INCLUDING ALL);
WITH desired(design_index, old_attack, old_defense, new_attack, new_defense) AS (
    VALUES
    (9, 1250, 650, 1150, 650),
    (10, 650, 1300, 650, 1200),
    (13, 900, 1600, 900, 1500),
    (18, 1700, 2000, 1650, 1950),
    (23, 1150, 700, 1050, 700),
    (26, 400, 1450, 400, 1400),
    (31, 1400, 1500, 1350, 1450),
    (38, 1200, 850, 1000, 750),
    (41, 800, 900, 750, 850),
    (43, 1350, 800, 1400, 800),
    (45, 1550, 1400, 1450, 1300),
    (47, 1800, 1500, 1650, 1450),
    (49, 1900, 1350, 1850, 1350),
    (53, 1250, 800, 1100, 700),
    (54, 500, 1200, 500, 1150),
    (57, 1750, 1450, 1550, 1300),
    (60, 1050, 1600, 1050, 1550),
    (62, 1600, 1900, 1500, 1850),
    (63, 1500, 2100, 1500, 2050),
    (69, 1100, 1250, 1000, 1250),
    (73, 1600, 2050, 1550, 2000)
), saved AS (
    INSERT INTO arena_balance_v5_backup (card_id, card_name, art_index, old_attack, old_defense, new_attack, new_defense)
    SELECT c.id,c.name,c.art_index,c.attack,c.defense,d.new_attack,d.new_defense
    FROM cards c JOIN desired d ON c.design_index=d.design_index
    WHERE c.retired IS NOT TRUE AND (c.attack,c.defense)=(d.old_attack,d.old_defense)
    ON CONFLICT (card_id) DO NOTHING
    RETURNING card_id,new_attack,new_defense
)
UPDATE cards c SET attack=saved.new_attack,defense=saved.new_defense FROM saved WHERE c.id=saved.card_id;
