-- Follow-up cross-archetype tuning based on deterministic tactical duel simulations.
CREATE TABLE IF NOT EXISTS arena_balance_v6_tuning_backup (LIKE arena_balance_v6_backup INCLUDING ALL);
WITH desired(design_index, old_attack, old_defense, new_attack, new_defense) AS (
    VALUES
    (12, 1500, 850, 1450, 850),
    (15, 1700, 1150, 1600, 1150),
    (19, 2200, 1200, 2100, 1200),
    (42, 1350, 950, 1450, 950),
    (43, 1450, 850, 1550, 850),
    (46, 1250, 1750, 1400, 1750),
    (47, 1650, 1450, 1700, 1450),
    (53, 1200, 750, 1300, 750),
    (55, 1250, 1150, 1300, 1150),
    (57, 1550, 1300, 1650, 1300),
    (58, 1350, 1650, 1450, 1650),
    (59, 1550, 1250, 1600, 1250),
    (61, 1450, 1800, 1550, 1800),
    (62, 1450, 1900, 1500, 1900),
    (70, 2250, 1000, 2150, 1000)
), saved AS (
    INSERT INTO arena_balance_v6_tuning_backup(card_id, card_name, art_index, old_attack, old_defense, new_attack, new_defense)
    SELECT c.id,c.name,c.art_index,c.attack,c.defense,d.new_attack,d.new_defense
    FROM cards c JOIN desired d ON c.design_index=d.design_index
    WHERE c.retired IS NOT TRUE AND (c.attack,c.defense)=(d.old_attack,d.old_defense)
    ON CONFLICT (card_id) DO NOTHING
    RETURNING card_id,new_attack,new_defense
)
UPDATE cards c SET attack=saved.new_attack,defense=saved.new_defense FROM saved WHERE c.id=saved.card_id;