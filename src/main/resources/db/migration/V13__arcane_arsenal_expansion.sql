-- Expand the original, collectible support inventory without replacing existing card identities.
ALTER TABLE cards DROP CONSTRAINT cards_art_index_range;
ALTER TABLE cards ADD CONSTRAINT cards_art_index_range CHECK (art_index BETWEEN 0 AND 99);
ALTER TABLE cards DROP CONSTRAINT cards_tactic_check;
ALTER TABLE cards ADD CONSTRAINT cards_tactic_check CHECK (tactic_key IS NULL OR
    (tactic_key IN ('WAR_CHANT', 'MENDING_SIGIL', 'TIDAL_INSIGHT', 'EMBER_PULSE', 'AEGIS_SEAL', 'SNARE_RUNE', 'MIRROR_WARD', 'THORN_REBUKE', 'FORGED_MOMENTUM', 'CINDER_COVENANT', 'CURRENT_COMPASS', 'MIST_GATE', 'GRAVE_LANTERN', 'VEIL_PACT', 'VERDANT_BULWARK', 'THORN_REBIRTH', 'ASHEN_AMBUSH', 'FURNACE_ECHO', 'RIPTIDE_BIND', 'UNDERTOW_GATE', 'PHANTOM_TOLL', 'CRYPT_REVERSAL', 'ROOTSNARE', 'CANOPY_SANCTUARY') AND attack = 0 AND defense = 0));

INSERT INTO cards(name,element,rarity,attack,defense,description,art_index,retired,tactic_key) VALUES
('Forged Momentum','Ember','RARE',0,0,'Your next Ember attack against Guard gains 250 ATK and up to 400 piercing damage. Does not stack with innate Pierce.',84,false,'FORGED_MOMENTUM'),
('Cinder Covenant','Ember','SUPER_RARE',0,0,'With at least two Ember allies, each Ember ally gains 350 ATK for its next clash (does not stack with Rally).',85,false,'CINDER_COVENANT'),
('Current Compass','Tide','COMMON',0,0,'With a Tide ally, search the first Tide monster of level 3 or lower. Uses the shared bonus-draw limit.',86,false,'CURRENT_COMPASS'),
('Mist Gate','Tide','SUPER_RARE',0,0,'With a Tide ally, return the highest-level opposing monster of level 3 or lower to hand. Shares Recall''s once-per-turn limit; Anchor can resist.',87,false,'MIST_GATE'),
('Grave Lantern','Hollow','COMMON',0,0,'Recover the latest Hollow monster of level 2 or lower from discard. Shares the once-per-round recovery limit.',88,false,'GRAVE_LANTERN'),
('Veil Pact','Hollow','RARE',0,0,'With a Hollow ally, the strongest opposing monster loses 350 ATK and DEF for its next clash. Does not stack.',89,false,'VEIL_PACT'),
('Verdant Bulwark','Ironwood','COMMON',0,0,'While set, Ironwood allies in Guard gain 250 DEF. Discard after the first Ironwood Guard is attacked.',90,false,'VERDANT_BULWARK'),
('Thorn Rebirth','Ironwood','RARE',0,0,'With an Ironwood ally in Guard, recover the latest Ironwood monster of level 3 or lower from discard and heal 300 HP. Shares the recovery limit.',91,false,'THORN_REBIRTH'),
('Ashen Ambush','Ember','COMMON',0,0,'When an attack threatens an Ember ally, reduce the attacker ATK by 350 for that clash and deal 200 core damage.',92,false,'ASHEN_AMBUSH'),
('Furnace Echo','Ember','RARE',0,0,'When an enemy Magic targets one of your support cards for destruction, cancel that removal and deal 250 core damage. Consumes this trap instead.',93,false,'FURNACE_ECHO'),
('Riptide Bind','Tide','COMMON',0,0,'When a level 4 or higher monster attacks while you control a Tide ally, reduce its ATK by 500 for that clash.',94,false,'RIPTIDE_BIND'),
('Undertow Gate','Tide','SUPER_RARE',0,0,'When a level 3 or lower monster attacks your Tide Guard, return the attacker to hand after the clash if it survives and its hand has room. Anchor can resist.',95,false,'UNDERTOW_GATE'),
('Phantom Toll','Hollow','RARE',0,0,'When an enemy deploys a level 5 or higher monster while you control Hollow, deal 350 core damage and weaken the new monster by 250 ATK and DEF for its next clash.',96,false,'PHANTOM_TOLL'),
('Crypt Reversal','Hollow','SUPER_RARE',0,0,'When an attack threatens a Hollow ally, add 650 to its compared combat stat for that clash.',97,false,'CRYPT_REVERSAL'),
('Rootsnare','Ironwood','RARE',0,0,'When an attack threatens your Ironwood Guard, reduce attacker ATK by 450 for this clash. If it survives, weaken its ATK and DEF by 200 for its next clash.',98,false,'ROOTSNARE'),
('Canopy Sanctuary','Ironwood','SUPER_RARE',0,0,'When your Ironwood Guard is attacked, gain 350 DEF for that clash, then heal up to 300 core HP if you survive.',99,false,'CANOPY_SANCTUARY');
