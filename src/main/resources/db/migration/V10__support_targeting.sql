-- Preserve administrator-customized descriptions while updating the original spell's rules.
UPDATE cards SET description = 'Deal 300 core damage (450 with an Ember ally in Strike), or destroy one opposing Magic/Trap without triggering it.'
WHERE tactic_key = 'EMBER_PULSE' AND retired IS NOT TRUE
  AND description = 'Deal 300 core damage (450 with an Ember ally in Strike).';
