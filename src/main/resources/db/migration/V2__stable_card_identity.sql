ALTER TABLE cards ADD COLUMN IF NOT EXISTS design_index integer;

-- Prefer a recorded original ID, then the oldest exact legacy match.
WITH designs(design_index, original_name) AS (VALUES
    (0, 'Inferno Dragon'),
    (1, 'Phantom Knight'),
    (2, 'Frost Titan'),
    (3, 'Forest Guardian'),
    (4, 'Bone Warrior'),
    (5, 'Celestial Phoenix'),
    (6, 'Lantern Imp'),
    (7, 'Ash Hound'),
    (8, 'Cinder Moth'),
    (9, 'Furnace Rat'),
    (10, 'Sootbound Squire'),
    (11, 'Hearth Wisp'),
    (12, 'Kiln Jackal'),
    (13, 'Brass Salamander'),
    (14, 'Coalwing Harrier'),
    (15, 'Ember Duelist'),
    (16, 'Magma Tortoise'),
    (17, 'Ashglass Oracle'),
    (18, 'Crownforge Giant'),
    (19, 'Furnace Seraph'),
    (20, 'Sunvault Wyrm'),
    (21, 'Shell Courier'),
    (22, 'Reed Lurker'),
    (23, 'Salt Finch'),
    (24, 'Foam Sprite'),
    (25, 'Silt Scout'),
    (26, 'Canal Toad'),
    (27, 'Pearl Watcher'),
    (28, 'Riptide Stag'),
    (29, 'Kelp Bladesmith'),
    (30, 'Brine Seer'),
    (31, 'Drowned Librarian'),
    (32, 'Squall Manta'),
    (33, 'Abalone Colossus'),
    (34, 'Glasswake Leviathan'),
    (35, 'Moonwell Sovereign'),
    (36, 'Moss Candle'),
    (37, 'Chalk Skitter'),
    (38, 'Bell Crow'),
    (39, 'Dustbound Page'),
    (40, 'Gutter Shade'),
    (41, 'Grave Cricket'),
    (42, 'Crypt Locksmith'),
    (43, 'Veil Lynx'),
    (44, 'Oxbone Herald'),
    (45, 'Dusk Mummer'),
    (46, 'Mirror Warden'),
    (47, 'Ossuary Elk'),
    (48, 'Inkstone Golem'),
    (49, 'Nightglass Weaver'),
    (50, 'Bellcrypt Regent'),
    (51, 'Thorn Runner'),
    (52, 'Bark Beetle'),
    (53, 'Flint Hare'),
    (54, 'Pollen Sentry'),
    (55, 'Root Fox'),
    (56, 'Sapling Smith'),
    (57, 'Bracken Archer'),
    (58, 'Verdigris Boar'),
    (59, 'Pinebound Swordsman'),
    (60, 'Copper Badger'),
    (61, 'Canopy Sentinel'),
    (62, 'Alloy Ram'),
    (63, 'Orchard Bastion'),
    (64, 'Mistral Hart'),
    (65, 'Tangleroot Behemoth'),
    (66, 'Kiln Tinker'),
    (67, 'Glassfin Runner'),
    (68, 'Briar Lantern'),
    (69, 'Vault Scribe'),
    (70, 'Cinder Bison'),
    (71, 'Floodgate Sentry'),
    (72, 'Barrow Harpist'),
    (73, 'Grove Ironclad'),
    (74, 'Caldera Astronomer'),
    (75, 'Starfall Nautilus')
), candidates AS (
    SELECT c.id, d.design_index,
           row_number() OVER (PARTITION BY d.design_index
                              ORDER BY (b.card_id IS NOT NULL) DESC, c.id) AS priority
    FROM designs d
    JOIN cards c ON (c.art_index = d.design_index AND c.name = d.original_name)
        OR EXISTS (SELECT 1 FROM monster_balance_v1_backup old
                   WHERE old.card_id = c.id AND old.art_index = d.design_index
                     AND old.card_name = d.original_name)
    LEFT JOIN monster_balance_v1_backup b ON b.card_id = c.id
        AND b.art_index = d.design_index AND b.card_name = d.original_name
), selected AS (
    SELECT DISTINCT ON (id) id, design_index
    FROM candidates WHERE priority = 1 ORDER BY id, design_index
)
UPDATE cards c SET design_index = selected.design_index
FROM selected WHERE c.id = selected.id AND c.design_index IS NULL;

CREATE UNIQUE INDEX IF NOT EXISTS cards_design_index_unique ON cards(design_index);
ALTER TABLE cards ADD CONSTRAINT cards_design_index_range CHECK (design_index IS NULL OR design_index BETWEEN 0 AND 75);
