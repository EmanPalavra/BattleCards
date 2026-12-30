-- Retain a per-card audit of the original stats when the arena balance is applied.
CREATE TABLE IF NOT EXISTS arena_balance_v3_backup (LIKE monster_balance_v1_backup INCLUDING ALL);

-- Update only the original support descriptions; the runtime effect is keyed by tactic identity.
UPDATE cards c SET description = revised.new_description
FROM (VALUES
    ('WAR_CHANT', 'Your next attack gains 350 ATK.', 'Next attack: +350 ATK (+450 for an Ember attacker).'),
    ('MENDING_SIGIL', 'Restore up to 700 core HP.', 'Heal up to 550 core HP (850 with a Tide ally in Guard).'),
    ('TIDAL_INSIGHT', 'Draw up to two cards, without exceeding the hand limit.', 'Draw 1 card (2 with a Tide monster on your field).'),
    ('EMBER_PULSE', 'Deal 450 damage to the opposing core.', 'Deal 300 core damage (450 with an Ember ally in Strike).'),
    ('AEGIS_SEAL', 'Absorb up to 600 damage from the next attack that damages your core.', 'Absorb up to 650 core damage from the next damaging attack.'),
    ('SNARE_RUNE', 'Reduce the next incoming attack by 400 ATK.', 'Next attack that threatens your monster: reduce the attacker''s ATK by 450 for that clash.'),
    ('MIRROR_WARD', 'Absorb up to 950 damage from the next direct attack.', 'Next direct attack: absorb up to 1100 damage and deal 250 damage back.'),
    ('THORN_REBUKE', 'Deal 350 damage to the attacking core when an enemy attacks.', 'When your Guard monster is attacked, deal 400 core damage. An Ironwood Guard also weakens the attacker by 350 ATK.')
) AS revised(tactic_key, old_description, new_description)
WHERE c.tactic_key = revised.tactic_key AND c.description = revised.old_description AND c.retired IS NOT TRUE;
