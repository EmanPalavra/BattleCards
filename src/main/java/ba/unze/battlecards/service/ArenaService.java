package ba.unze.battlecards.service;

import ba.unze.battlecards.model.ArenaDifficulty;
import ba.unze.battlecards.config.ArenaRules;
import ba.unze.battlecards.repository.CardRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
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
        var opponents = RivalDeckBuilder.build(cards.findActive(), element, deck.cards().size(), random);
        return new ArenaMatch(deckId, deck.name(), deck.cards(), rival.getLabel(), opponents, difficulty, rules, random);
    }
}
