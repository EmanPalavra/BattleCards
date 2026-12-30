-- Neutral support identities and the new tribute-summon balance. Existing ownership and deck references are retained.
UPDATE cards SET element = 'Neutral' WHERE tactic_key IS NOT NULL;
ALTER TABLE cards ADD CONSTRAINT cards_neutral_support CHECK (tactic_key IS NULL OR element = 'Neutral');
CREATE TABLE IF NOT EXISTS arena_balance_v6_backup (LIKE arena_balance_v5_backup INCLUDING ALL);
WITH desired(design_index, old_attack, old_defense, new_attack, new_defense) AS (
    VALUES
    (6, 400, 650, 400, 850),
    (7, 1150, 450, 1250, 450),
    (8, 550, 800, 550, 900),
    (9, 1150, 650, 1200, 650),
    (10, 650, 1200, 650, 1300),
    (11, 550, 1050, 550, 1150),
    (12, 1400, 850, 1500, 850),
    (13, 900, 1500, 950, 1600),
    (14, 1350, 550, 1450, 550),
    (15, 1650, 1150, 1700, 1150),
    (17, 1350, 1450, 1400, 1500),
    (18, 1650, 1950, 1900, 2100),
    (19, 1950, 1000, 2200, 1200),
    (20, 2150, 1450, 2600, 1600),
    (21, 850, 1100, 850, 1150),
    (22, 1000, 1050, 1100, 1100),
    (23, 1050, 700, 1150, 750),
    (24, 450, 950, 450, 1000),
    (25, 900, 1050, 950, 1100),
    (26, 400, 1400, 450, 1450),
    (27, 850, 1550, 900, 1550),
    (29, 1650, 1000, 1550, 1100),
    (30, 1350, 1300, 1350, 1350),
    (31, 1350, 1450, 1450, 1450),
    (32, 1850, 1100, 1800, 1150),
    (33, 1500, 2300, 1700, 2450),
    (34, 2250, 1500, 2600, 1700),
    (35, 1800, 1950, 2100, 2150),
    (36, 300, 750, 350, 850),
    (37, 800, 850, 850, 950),
    (38, 1000, 750, 1050, 800),
    (39, 500, 1050, 500, 1150),
    (40, 800, 750, 850, 800),
    (41, 750, 850, 750, 900),
    (42, 1250, 950, 1350, 950),
    (43, 1400, 800, 1450, 850),
    (44, 1000, 1200, 1100, 1300),
    (45, 1450, 1300, 1500, 1350),
    (46, 1150, 1700, 1250, 1750),
    (48, 1400, 2100, 1650, 2300),
    (49, 1850, 1350, 2150, 1500),
    (50, 2200, 1750, 2600, 1850),
    (51, 1000, 1050, 1100, 1050),
    (52, 400, 1050, 400, 1100),
    (53, 1100, 700, 1200, 750),
    (54, 500, 1150, 550, 1200),
    (55, 1200, 1100, 1250, 1150),
    (56, 900, 950, 850, 1050),
    (58, 1300, 1600, 1350, 1650),
    (60, 1050, 1550, 1100, 1600),
    (61, 1500, 1800, 1450, 1800),
    (62, 1500, 1850, 1450, 1900),
    (63, 1500, 2050, 1850, 2300),
    (64, 2200, 1600, 2250, 1700),
    (65, 2200, 2200, 2600, 2600),
    (66, 650, 1000, 700, 1050),
    (67, 1100, 550, 1150, 650),
    (68, 500, 1150, 550, 1250),
    (69, 1000, 1250, 1150, 1300),
    (70, 2100, 850, 2250, 1000),
    (71, 1000, 1800, 1100, 1850),
    (72, 1250, 1450, 1300, 1550),
    (73, 1550, 2000, 1850, 2250),
    (74, 1750, 1350, 2100, 1550),
    (75, 2100, 1950, 2450, 2400)
), saved AS (
    INSERT INTO arena_balance_v6_backup(card_id, card_name, art_index, old_attack, old_defense, new_attack, new_defense)
    SELECT c.id, c.name, c.art_index, c.attack, c.defense, d.new_attack, d.new_defense
    FROM cards c JOIN desired d ON c.design_index = d.design_index
    WHERE c.retired IS NOT TRUE AND (c.attack, c.defense) = (d.old_attack, d.old_defense)
    ON CONFLICT (card_id) DO NOTHING
    RETURNING card_id, new_attack, new_defense
)
UPDATE cards c SET attack=saved.new_attack, defense=saved.new_defense FROM saved WHERE c.id=saved.card_id;
UPDATE cards SET description = 'When an attack threatens your monster, reduce the attacking monster ATK by 350 for that clash. If your threatened ally is Ember, also deal 200 core damage.' WHERE tactic_key = 'ASHEN_AMBUSH';
UPDATE cards SET description = 'When your Guard monster is attacked, gain 250 DEF for the clash. An Ironwood Guard gains 350 DEF instead and heals 300 HP after the clash if you survive.' WHERE tactic_key = 'CANOPY_SANCTUARY';
UPDATE cards SET description = 'With at least two allied monsters, each ally in Strike gains 200 ATK for its next clash (350 if Ember). Does not stack with Rally.' WHERE tactic_key = 'CINDER_COVENANT';
UPDATE cards SET description = 'When an attack threatens your monster, add 450 to its compared combat stat for that clash (650 if Hollow).' WHERE tactic_key = 'CRYPT_REVERSAL';
UPDATE cards SET description = 'Search the first monster of level 2 or lower; with a Tide ally, search a matching Tide monster of level 3 or lower instead. Uses the shared bonus-draw limit.' WHERE tactic_key = 'CURRENT_COMPASS';
UPDATE cards SET description = 'Deal 300 core damage (450 with an Ember ally in Strike), or pay 500 core HP to destroy one opposing support card. Counter traps may react.' WHERE tactic_key = 'EMBER_PULSE';
UPDATE cards SET description = 'Your next attack against Guard gains 150 ATK and up to 250 piercing damage; an Ember attacker gains 250 ATK and up to 400 Pierce instead. Does not stack with innate Pierce.' WHERE tactic_key = 'FORGED_MOMENTUM';
UPDATE cards SET description = 'Recover the latest monster of level 2 or lower from discard. With a Hollow ally and room, revive a Hollow target in Guard instead using the special summon limit. Shared recovery limit.' WHERE tactic_key = 'GRAVE_LANTERN';
UPDATE cards SET description = 'Return an opposing level 2 or lower monster to hand for 350 HP. With a Tide ally, return level 3 or lower without the HP cost. Shares Recall limit; Anchor resists.' WHERE tactic_key = 'MIST_GATE';
UPDATE cards SET description = 'When your rival summons a level 7 or higher monster, deal 350 core damage and weaken it by 250 ATK/DEF for its next clash. With Hollow, this reacts to level 5 or higher.' WHERE tactic_key = 'PHANTOM_TOLL';
UPDATE cards SET description = 'When an opposing level 7 or higher monster attacks, interrupt the attack and force it into Guard. With a Tide ally, this also affects level 4 or higher attackers.' WHERE tactic_key = 'RIPTIDE_BIND';
UPDATE cards SET description = 'Draw one card. With a Tide ally, pay 700 core HP to draw two instead if the shared bonus-draw limit is unused and hand space permits.' WHERE tactic_key = 'TIDAL_INSIGHT';
UPDATE cards SET description = 'Choose an enemy monster; force it into Guard, seal its monster effect and weaken it by 350 ATK/DEF until its next clash. Pay 400 HP unless you control Hollow.' WHERE tactic_key = 'VEIL_PACT';
