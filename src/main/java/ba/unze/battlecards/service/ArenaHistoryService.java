package ba.unze.battlecards.service;

import ba.unze.battlecards.config.ArenaRules;
import ba.unze.battlecards.model.ArenaBattle;
import ba.unze.battlecards.model.ArenaDifficulty;
import ba.unze.battlecards.model.ArenaOutcome;
import ba.unze.battlecards.repository.ArenaBattleRepository;
import ba.unze.battlecards.repository.UserAccountRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.*;

@Service
public class ArenaHistoryService {
    private final ArenaBattleRepository battles;
    private final UserAccountRepository accounts;
    private final ArenaRules rules;

    public ArenaHistoryService(ArenaBattleRepository battles, UserAccountRepository accounts, ArenaRules rules) {
        this.battles = battles;
        this.accounts = accounts;
        this.rules = rules;
    }

    @Transactional
    public ArenaBattle complete(String username, ArenaMatch.Completion match) {
        if (match == null || match.outcome() == ArenaOutcome.ACTIVE || match.deckId() <= 0) {
            throw new IllegalArgumentException("Only an authoritative completed match may be recorded.");
        }
        var recorded = battles.findByMatchIdAndAccountUsername(match.matchId(), username);
        if (recorded.isPresent()) return recorded.get();
        // The account row lock serializes rewards across tabs and sessions; match_id makes completion idempotent.
        var account = accounts.findForUpdate(username).orElseThrow();
        var existing = battles.findById(match.matchId());
        if (existing.isPresent()) {
            if (!account.getId().equals(existing.get().getAccountId())) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
            return existing.get();
        }
        int reward = 0;
        if (match.outcome() == ArenaOutcome.VICTORY && remaining(account.getId(), match.completedAt()) > 0) {
            reward = account.awardArenaCoins(configuredReward(match.difficulty()));
        }
        return battles.saveAndFlush(new ArenaBattle(match.matchId(), account, match.deckId(), match.deckName(),
            match.rivalName(), match.difficulty(), match.outcome(), match.startingHp(), match.playerHp(),
            match.rivalHp(), match.rounds(), match.durationSeconds(), match.deployments(), match.attacks(),
            reward, match.completedAt(), match.reason()));
    }

    @Transactional(readOnly = true)
    public int remainingToday(String username) {
        var account = accounts.findByUsername(username).orElseThrow();
        return remaining(account.getId(), Instant.now());
    }

    private int remaining(long accountId, Instant instant) {
        LocalDate day = instant.atOffset(ZoneOffset.UTC).toLocalDate();
        Instant start = day.atStartOfDay().toInstant(ZoneOffset.UTC);
        Instant end = day.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC);
        return Math.max(0, rules.dailyRewardLimit() - (int) battles.rewardedBetween(accountId, start, end));
    }

    public int configuredReward(ArenaDifficulty difficulty) {
        return switch (difficulty) {
            case EASY -> rules.easyReward();
            case NORMAL -> rules.normalReward();
            case HARD -> rules.hardReward();
            case EXPERT -> rules.expertReward();
        };
    }

    @Transactional(readOnly = true)
    public Page<ArenaBattle> history(String username, ArenaOutcome outcome, ArenaDifficulty difficulty, int page) {
        if (outcome == ArenaOutcome.ACTIVE) outcome = null;
        ArenaOutcome filter = outcome;
        return PageSupport.fetch(page, 15, pageable -> battles.history(username, filter, difficulty, pageable));
    }

    @Transactional(readOnly = true)
    public ArenaBattle detail(String username, UUID id) {
        return battles.findByMatchIdAndAccountUsername(id, username).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @Transactional(readOnly = true)
    public Statistics statistics(String username) {
        // Only the small projected result columns are loaded, in completion order.
        var records = battles.statistics(username);
        int wins = 0, defeats = 0, draws = 0, current = 0, best = 0, running = 0;
        long currency = 0;
        boolean firstStreak = true;
        Map<ArenaDifficulty, Integer> byDifficulty = new EnumMap<>(ArenaDifficulty.class);
        for (var difficulty : ArenaDifficulty.values()) byDifficulty.put(difficulty, 0);
        Map<Long, Integer> used = new LinkedHashMap<>();
        Map<Long, String> names = new HashMap<>();
        for (var battle : records) {
            currency += battle.getReward();
            used.merge(battle.getDeckId(), 1, Integer::sum);
            names.putIfAbsent(battle.getDeckId(), battle.getDeckName());
            switch (battle.getOutcome()) {
                case VICTORY -> {
                    wins++; running++; best = Math.max(best, running);
                    if (firstStreak) current++;
                    byDifficulty.merge(battle.getDifficulty(), 1, Integer::sum);
                }
                case DEFEAT -> { defeats++; running = 0; firstStreak = false; }
                case DRAW -> { draws++; running = 0; firstStreak = false; }
                default -> { }
            }
        }
        Long most = used.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(null);
        return new Statistics(records.size(), wins, defeats, draws, records.isEmpty() ? 0 : Math.round(wins * 1000.0 / records.size()) / 10.0,
            current, best, Collections.unmodifiableMap(byDifficulty), most == null ? "—" : names.get(most),
            most == null ? 0 : used.get(most), currency, battles.recent(username, PageRequest.of(0, 5)));
    }

    public record Statistics(int total, int wins, int defeats, int draws, double winRate, int currentStreak, int bestStreak,
                             Map<ArenaDifficulty, Integer> winsByDifficulty, String mostUsedDeck, int mostUsedCount, long coins,
                             List<ArenaBattle> recent) {}
}
