-- Progress is derived from immutable, server-recorded pack openings and completed arena battles.
-- Each source is aggregated separately so owning cards cannot multiply pack or battle totals.
CREATE VIEW player_progress_stats AS
WITH pack_stats AS (
    SELECT account_id, count(*) AS packs, sum(price) AS coins_spent
    FROM pack_openings GROUP BY account_id
), battle_stats AS (
    SELECT account_id, count(*) AS battles,
        count(*) FILTER (WHERE outcome = 'VICTORY') AS victories,
        count(*) FILTER (WHERE outcome = 'DEFEAT') AS defeats,
        count(*) FILTER (WHERE outcome = 'DRAW') AS draws,
        sum(CASE WHEN outcome = 'VICTORY' THEN
            CASE difficulty WHEN 'EASY' THEN 60 WHEN 'NORMAL' THEN 100
                WHEN 'HARD' THEN 150 WHEN 'EXPERT' THEN 220 ELSE 0 END
            WHEN outcome = 'DRAW' THEN 20 ELSE 0 END) AS battle_xp
    FROM arena_battles GROUP BY account_id
), collection_stats AS (
    SELECT uc.account_id, count(*) AS unique_cards, sum(uc.quantity) AS copies,
        count(*) FILTER (WHERE c.retired IS NOT TRUE) AS active_owned
    FROM user_cards uc JOIN cards c ON c.id = uc.card_id GROUP BY uc.account_id
)
SELECT a.id AS account_id, a.username,
    coalesce(p.packs, 0) AS packs, coalesce(p.coins_spent, 0) AS coins_spent,
    coalesce(b.battles, 0) AS battles, coalesce(b.victories, 0) AS victories,
    coalesce(b.defeats, 0) AS defeats, coalesce(b.draws, 0) AS draws,
    coalesce(c.unique_cards, 0) AS unique_cards, coalesce(c.copies, 0) AS copies,
    coalesce(c.active_owned, 0) AS active_owned,
    coalesce(p.packs, 0) * 25 AS pack_xp, coalesce(b.battle_xp, 0) AS battle_xp,
    coalesce(p.packs, 0) * 25 + coalesce(b.battle_xp, 0) AS experience
FROM accounts a
LEFT JOIN pack_stats p ON p.account_id = a.id
LEFT JOIN battle_stats b ON b.account_id = a.id
LEFT JOIN collection_stats c ON c.account_id = a.id;

-- Identical XP and wins share a rank. Search and pagination happen after rank calculation.
CREATE VIEW player_rankings AS
SELECT p.*, dense_rank() OVER (ORDER BY experience DESC, victories DESC) AS player_rank
FROM player_progress_stats p;

