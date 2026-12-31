package ba.unze.battlecards.repository;

import ba.unze.battlecards.model.Rarity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class PlayerProfileRepository {
    private final JdbcTemplate jdbc;

    public PlayerProfileRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record Snapshot(long accountId, String username, long packs, long coinsSpent, long battles,
                           long victories, long defeats, long draws, long uniqueCards, long copies,
                           long activeOwned, long packXp, long battleXp, long experience, long rank) {}
    public record RarityCount(Rarity rarity, long collected, long available) {}

    private static final RowMapper<Snapshot> SNAPSHOT = (rs, row) -> new Snapshot(
        rs.getLong("account_id"), rs.getString("username"), rs.getLong("packs"), rs.getLong("coins_spent"),
        rs.getLong("battles"), rs.getLong("victories"), rs.getLong("defeats"), rs.getLong("draws"),
        rs.getLong("unique_cards"), rs.getLong("copies"), rs.getLong("active_owned"),
        rs.getLong("pack_xp"), rs.getLong("battle_xp"), rs.getLong("experience"), rs.getLong("player_rank"));

    public Snapshot player(String username) {
        return jdbc.queryForObject("SELECT * FROM player_rankings WHERE username = ?", SNAPSHOT, username);
    }

    public long playerCount() {
        return jdbc.queryForObject("SELECT count(*) FROM accounts", Long.class);
    }

    public Page<Snapshot> rankings(String search, Pageable pageable) {
        long count = jdbc.queryForObject("SELECT count(*) FROM accounts WHERE position(? in lower(username)) > 0",
            Long.class, search);
        var rows = jdbc.query("""
            SELECT * FROM player_rankings WHERE position(? in lower(username)) > 0
            ORDER BY player_rank, lower(username), account_id LIMIT ? OFFSET ?
            """, SNAPSHOT, search, pageable.getPageSize(), pageable.getOffset());
        return new PageImpl<>(rows, pageable, count);
    }

    public List<Snapshot> leaders(int limit) {
        return jdbc.query("""
            SELECT * FROM player_rankings ORDER BY player_rank, lower(username), account_id LIMIT ?
            """, SNAPSHOT, limit);
    }

    public List<RarityCount> rarityCounts(long accountId) {
        return jdbc.query("""
            SELECT c.rarity, count(uc.card_id) AS collected, count(*) AS available
            FROM cards c LEFT JOIN user_cards uc ON uc.card_id = c.id AND uc.account_id = ?
            WHERE c.retired IS NOT TRUE GROUP BY c.rarity
            """, (rs, row) -> new RarityCount(Rarity.valueOf(rs.getString("rarity")),
                rs.getLong("collected"), rs.getLong("available")), accountId);
    }
}
