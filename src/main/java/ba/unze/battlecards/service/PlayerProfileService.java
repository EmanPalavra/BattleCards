package ba.unze.battlecards.service;

import ba.unze.battlecards.model.ArenaBattle;
import ba.unze.battlecards.model.Rarity;
import ba.unze.battlecards.repository.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class PlayerProfileService {
    private final PlayerProfileRepository profiles;
    private final CardRepository cards;
    private final ArenaBattleRepository battles;
    private final DeckRepository decks;

    public PlayerProfileService(PlayerProfileRepository profiles, CardRepository cards, ArenaBattleRepository battles,
                                DeckRepository decks) {
        this.profiles = profiles;
        this.cards = cards;
        this.battles = battles;
        this.decks = decks;
    }

    public record RarityProgress(Rarity rarity, long collected, long available, int percent) {}
    public record Profile(PlayerProfileRepository.Snapshot stats, PlayerProgression.Level level,
                          long players, long catalogueSize, int collectionPercent, long deckCount, int winRate,
                          List<RarityProgress> rarities, List<ArenaBattle> recentBattles, List<RankEntry> leaders) {}
    public record RankEntry(PlayerProfileRepository.Snapshot stats, PlayerProgression.Level level, boolean own) {}
    public record Leaderboard(RankEntry own, long players, String search, Page<RankEntry> entries) {}

    public Profile profile(String username) {
        var player = profiles.player(username);
        long total = cards.countActive();
        Map<Rarity, PlayerProfileRepository.RarityCount> counts = profiles.rarityCounts(player.accountId()).stream()
            .collect(Collectors.toMap(PlayerProfileRepository.RarityCount::rarity, Function.identity()));
        var rarity = Arrays.stream(Rarity.values()).map(value -> {
            var row = counts.getOrDefault(value, new PlayerProfileRepository.RarityCount(value, 0, 0));
            return new RarityProgress(value, row.collected(), row.available(), percent(row.collected(), row.available()));
        }).toList();
        return new Profile(player, PlayerProgression.level(player.experience()), profiles.playerCount(), total,
            percent(player.activeOwned(), total), decks.countByAccountUsername(username),
            percent(player.victories(), player.battles()), rarity,
            battles.history(username, null, null, PageRequest.of(0, 5)).getContent(),
            profiles.rankings("", PageRequest.of(0, 3)).map(row -> entry(row, username)).getContent());
    }

    public Leaderboard leaderboard(String username, String query, int page) {
        String search = query == null ? "" : query.strip().toLowerCase(Locale.ROOT);
        if (search.length() > 40) search = search.substring(0, 40);
        String term = search;
        var entries = PageSupport.fetch(page, 15, pageable -> profiles.rankings(term, pageable))
            .map(row -> entry(row, username));
        return new Leaderboard(entry(profiles.player(username), username), profiles.playerCount(), term, entries);
    }

    private RankEntry entry(PlayerProfileRepository.Snapshot snapshot, String username) {
        return new RankEntry(snapshot, PlayerProgression.level(snapshot.experience()), snapshot.username().equals(username));
    }

    private static int percent(long numerator, long denominator) {
        return denominator == 0 ? 0 : (int) Math.round(100.0 * numerator / denominator);
    }
}
