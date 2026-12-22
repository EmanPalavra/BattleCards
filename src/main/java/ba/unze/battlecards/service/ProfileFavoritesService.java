package ba.unze.battlecards.service;

import ba.unze.battlecards.model.Card;
import ba.unze.battlecards.repository.UserAccountRepository;
import ba.unze.battlecards.repository.UserCardRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ProfileFavoritesService {
    public static final int LIMIT = 5;
    private final UserAccountRepository accounts;
    private final UserCardRepository inventory;

    public ProfileFavoritesService(UserAccountRepository accounts, UserCardRepository inventory) {
        this.accounts = accounts;
        this.inventory = inventory;
    }

    @Transactional(readOnly = true)
    public Showcase showcase(String username) {
        var user = accounts.findByUsername(username).orElseThrow();
        var owned = ownedCards(username);
        var favorites = user.getFavoriteCardIds().stream().map(owned::get).filter(Objects::nonNull).toList();
        return new Showcase(favorites, List.copyOf(owned.values()));
    }

    @Transactional
    public void save(String username, List<Long> submitted) {
        var user = accounts.findForUpdate(username).orElseThrow();
        var ids = submitted.stream().filter(Objects::nonNull).toList();
        if (ids.size() > LIMIT || new HashSet<>(ids).size() != ids.size()) {
            throw new IllegalArgumentException("Choose up to five different cards.");
        }
        if (!ownedCards(username).keySet().containsAll(ids)) {
            throw new IllegalArgumentException("Choose cards from your own collection.");
        }
        user.setFavoriteCardIds(ids);
    }

    private Map<Long, Card> ownedCards(String username) {
        return inventory.findCollection(username).stream().map(entry -> entry.getCard())
            .collect(Collectors.toMap(Card::getId, Function.identity(), (first, ignored) -> first, java.util.LinkedHashMap::new));
    }

    public record Showcase(List<Card> favorites, List<Card> owned) {}
}
