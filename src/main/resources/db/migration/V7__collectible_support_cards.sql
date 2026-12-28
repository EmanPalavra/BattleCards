-- Support effects are stable identities, independent of card name, element and artwork.
ALTER TABLE cards ADD COLUMN tactic_key varchar(30);
ALTER TABLE cards DROP CONSTRAINT cards_art_index_range;
ALTER TABLE cards ADD CONSTRAINT cards_art_index_range CHECK (art_index BETWEEN 0 AND 83);
ALTER TABLE cards ADD CONSTRAINT cards_tactic_check CHECK (
    tactic_key IS NULL OR (tactic_key IN ('WAR_CHANT','MENDING_SIGIL','TIDAL_INSIGHT','EMBER_PULSE',
       'AEGIS_SEAL','SNARE_RUNE','MIRROR_WARD','THORN_REBUKE') AND attack = 0 AND defense = 0));
CREATE UNIQUE INDEX cards_tactic_identity_idx ON cards(tactic_key) WHERE tactic_key IS NOT NULL;

INSERT INTO cards(name,element,rarity,attack,defense,description,art_index,retired,tactic_key) VALUES
('War Chant','Ember','COMMON',0,0,'Your next attack gains 350 ATK.',76,false,'WAR_CHANT'),
('Mending Sigil','Tide','COMMON',0,0,'Restore up to 700 core HP.',77,false,'MENDING_SIGIL'),
('Tidal Insight','Tide','RARE',0,0,'Draw up to two cards, without exceeding the hand limit.',78,false,'TIDAL_INSIGHT'),
('Ember Pulse','Ember','SUPER_RARE',0,0,'Deal 450 damage to the opposing core.',79,false,'EMBER_PULSE'),
('Aegis Seal','Hollow','COMMON',0,0,'Absorb up to 600 damage from the next attack that damages your core.',80,false,'AEGIS_SEAL'),
('Snare Rune','Hollow','RARE',0,0,'Reduce the next incoming attack by 400 ATK.',81,false,'SNARE_RUNE'),
('Mirror Ward','Hollow','SUPER_RARE',0,0,'Absorb up to 950 damage from the next direct attack.',82,false,'MIRROR_WARD'),
('Thorn Rebuke','Ironwood','RARE',0,0,'Deal 350 damage to the attacking core when an enemy attacks.',83,false,'THORN_REBUKE');
