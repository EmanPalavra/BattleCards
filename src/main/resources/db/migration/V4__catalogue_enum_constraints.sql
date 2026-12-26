-- Retire obsolete enum values before enforcing the current catalogue vocabulary.
ALTER TABLE cards DROP CONSTRAINT IF EXISTS cards_rarity_check;
ALTER TABLE packs DROP CONSTRAINT IF EXISTS packs_cover_check;
UPDATE cards SET rarity = 'RARE' WHERE rarity = 'UNCOMMON';
UPDATE cards SET rarity = 'ULTRA_RARE' WHERE rarity = 'EPIC';
UPDATE cards SET rarity = 'SECRET_RARE' WHERE rarity = 'LEGENDARY';
ALTER TABLE cards ADD CONSTRAINT cards_rarity_check
    CHECK (rarity IN ('COMMON','RARE','SUPER_RARE','ULTRA_RARE','SECRET_RARE','ULTIMATE_RARE','ASTRAL_RARE'));
ALTER TABLE packs ADD CONSTRAINT packs_cover_check
    CHECK (cover IN ('EMBER','TIDE','HOLLOW','IRONWOOD','WRATH','ASTRAL','THRONE'));
