package ba.unze.battlecards.repository;

import ba.unze.battlecards.model.ArenaBattle;
import ba.unze.battlecards.model.ArenaDifficulty;
import ba.unze.battlecards.model.ArenaOutcome;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ArenaBattleRepository extends JpaRepository<ArenaBattle, UUID> {
    Optional<ArenaBattle> findByMatchIdAndAccountUsername(UUID id, String username);

    @Query("select count(b) from ArenaBattle b where b.account.id = :id and b.reward > 0 and b.completedAt >= :start and b.completedAt < :end")
    long rewardedBetween(@Param("id") long id, @Param("start") Instant start, @Param("end") Instant end);

    @Query("select b from ArenaBattle b where b.account.username = :username and (:outcome is null or b.outcome = :outcome) and (:difficulty is null or b.difficulty = :difficulty) order by b.completedAt desc, b.matchId desc")
    Page<ArenaBattle> history(@Param("username") String username, @Param("outcome") ArenaOutcome outcome,
                              @Param("difficulty") ArenaDifficulty difficulty, Pageable pageable);

    @Query("select b from ArenaBattle b where b.account.username = :username order by b.completedAt desc, b.matchId desc")
    List<ArenaBattle> recent(@Param("username") String username, Pageable pageable);

    interface StatRow {
        ArenaOutcome getOutcome();
        ArenaDifficulty getDifficulty();
        long getDeckId();
        String getDeckName();
        int getReward();
    }

    @Query("select b.outcome as outcome, b.difficulty as difficulty, b.deckId as deckId, b.deckName as deckName, b.reward as reward from ArenaBattle b where b.account.username = :username order by b.completedAt desc, b.matchId desc")
    List<StatRow> statistics(@Param("username") String username);
}
