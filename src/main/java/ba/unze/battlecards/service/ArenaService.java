package ba.unze.battlecards.service;

import ba.unze.battlecards.model.Card;
import ba.unze.battlecards.model.ArenaDifficulty;
import ba.unze.battlecards.config.ArenaRules;
import ba.unze.battlecards.repository.CardRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

@Service
public class ArenaService {
    public enum Rival {
        EMBER("Ember Vanguard"), TIDE("Tide Oracle"), HOLLOW("Hollow Warden"), IRONWOOD("Ironwood Sentinel");
        private final String label;
        Rival(String label) { this.label = label; }
        public String getLabel() { return label; }
    }

    private final DeckService decks;
    private final CardRepository cards;
    private final ArenaRules rules;
    private final SecureRandom random = new SecureRandom();

    public ArenaService(DeckService decks, CardRepository cards, ArenaRules rules) {
        this.decks = decks;
        this.cards = cards;
        this.rules = rules;
    }

    @Transactional(readOnly = true)
    public ArenaMatch start(String username, long deckId, Rival rival, ArenaDifficulty difficulty) {
        var deck = decks.battleDeck(username, deckId);
        String element = rival.name().toLowerCase(Locale.ROOT);
        List<Card> pool = cards.findActive().stream()
            .filter(card -> !card.isSupport() && card.getElementFamilyKey().equals(element)).toList();
        if (pool.size() < 3 || pool.size() * DeckService.MAX_COPIES < deck.cards().size()) {
            throw new IllegalArgumentException("This rival is temporarily unavailable.");
        }
        List<Card> opponents = new ArrayList<>();
        var shuffled = new ArrayList<>(pool);
        Collections.shuffle(shuffled, random);
        // Mix affordable and high-level creatures before matching the player's deck size.
        var affordable = new java.util.ArrayDeque<>(shuffled.stream().filter(card -> card.getRank() <= 3).toList());
        var advanced = new java.util.ArrayDeque<>(shuffled.stream().filter(card -> card.getRank() > 3).toList());
        List<Card> ordered = new ArrayList<>();
        while (!affordable.isEmpty() || !advanced.isEmpty()) {
            for (int i = 0; i < 2 && !affordable.isEmpty(); i++) ordered.add(affordable.removeFirst());
            if (!advanced.isEmpty()) ordered.add(advanced.removeFirst());
        }
        // Allow repeated copies only when the rival pool is smaller than the deck.
        int supportCount = Math.min(4, Math.max(1, deck.cards().size() / 4));
        var support = new ArrayList<>(cards.findActive().stream().filter(Card::isSupport).toList());
        Collections.shuffle(support, random);
        support.sort(java.util.Comparator.comparing(c -> !c.getElementFamilyKey().equals(element)));
        supportCount = Math.min(supportCount, Math.min(support.size(), deck.cards().size() - 4));
        for (int i = 0; i < deck.cards().size() - supportCount; i++) opponents.add(ordered.get(i % ordered.size()));
        opponents.addAll(support.subList(0, supportCount));
        return new ArenaMatch(deckId, deck.name(), deck.cards(), rival.getLabel(), opponents, difficulty, rules, random);
    }
}
