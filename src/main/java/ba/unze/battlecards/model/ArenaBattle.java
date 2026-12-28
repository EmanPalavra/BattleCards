package ba.unze.battlecards.model;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "arena_battles")
public class ArenaBattle {
    @Id
    @Column(name = "match_id", nullable = false, updatable = false)
    private UUID matchId;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false, updatable = false)
    private UserAccount account;
    // The immutable deck identifier and display name are snapshots, not a foreign key.
    @Column(nullable = false, updatable = false)
    private long deckId;
    @Column(nullable = false, length = 48)
    private String deckName;
    @Column(nullable = false, length = 48)
    private String rivalName;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private ArenaDifficulty difficulty;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private ArenaOutcome outcome;
    @Column(nullable = false)
    private int startingHp;
    @Column(nullable = false)
    private int playerHp;
    @Column(nullable = false)
    private int rivalHp;
    @Column(nullable = false)
    private int rounds;
    @Column(nullable = false)
    private long durationSeconds;
    @Column(nullable = false)
    private int deployments;
    @Column(nullable = false)
    private int attacks;
    @Column(nullable = false)
    private int reward;
    @Column(nullable = false)
    private Instant completedAt;
    @Column(nullable = false, length = 48)
    private String reason;

    protected ArenaBattle() {}

    public ArenaBattle(UUID matchId, UserAccount account, long deckId, String deckName, String rivalName,
                       ArenaDifficulty difficulty, ArenaOutcome outcome, int startingHp, int playerHp, int rivalHp,
                       int rounds, long durationSeconds, int deployments, int attacks, int reward, Instant completedAt, String reason) {
        this.matchId = matchId;
        this.account = account;
        this.deckId = deckId;
        this.deckName = deckName;
        this.rivalName = rivalName;
        this.difficulty = difficulty;
        this.outcome = outcome;
        this.startingHp = startingHp;
        this.playerHp = playerHp;
        this.rivalHp = rivalHp;
        this.rounds = rounds;
        this.durationSeconds = durationSeconds;
        this.deployments = deployments;
        this.attacks = attacks;
        this.reward = reward;
        this.completedAt = completedAt;
        this.reason = reason;
    }

    public UUID getMatchId() { return matchId; }
    public Long getAccountId() { return account.getId(); }
    public long getDeckId() { return deckId; }
    public String getDeckName() { return deckName; }
    public String getRivalName() { return rivalName; }
    public ArenaDifficulty getDifficulty() { return difficulty; }
    public ArenaOutcome getOutcome() { return outcome; }
    public int getStartingHp() { return startingHp; }
    public int getPlayerHp() { return playerHp; }
    public int getRivalHp() { return rivalHp; }
    public int getRounds() { return rounds; }
    public long getDurationSeconds() { return durationSeconds; }
    public int getDeployments() { return deployments; }
    public int getAttacks() { return attacks; }
    public int getReward() { return reward; }
    public Instant getCompletedAt() { return completedAt; }
    public String getCompletedLabel() {
        return java.time.format.DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm", java.util.Locale.ENGLISH)
            .withZone(java.time.ZoneOffset.UTC).format(completedAt);
    }
    public String getReason() { return reason; }
    public String getDurationLabel() {
        return durationSeconds / 60 + "m " + durationSeconds % 60 + "s";
    }
}

