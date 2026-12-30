-- The enhanced draw shares a limit with Channel and Search to prevent excessive card advantage.
UPDATE cards SET description = 'Draw 1. With a Tide ally, 1 extra energy and room for two cards, draw 2 if the shared Channel/Search bonus is unused. Once per turn.'
WHERE tactic_key = 'TIDAL_INSIGHT' AND retired IS NOT TRUE
  AND description = 'Draw 1 card (2 with a Tide monster on your field).';
