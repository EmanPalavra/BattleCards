package ba.unze.battlecards.service;

import ba.unze.battlecards.dto.DeckForm;
import ba.unze.battlecards.model.Card;
import ba.unze.battlecards.model.Deck;
import ba.unze.battlecards.model.DeckCard;
import ba.unze.battlecards.model.UserCard;
import ba.unze.battlecards.repository.DeckRepository;
import ba.unze.battlecards.repository.UserAccountRepository;
import ba.unze.battlecards.repository.UserCardRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class DeckService {
    public static final int MIN_CARDS = 6;
    public static final int MAX_CARDS = 30;
    public static final int STANDARD_MIN_CARDS = 20;
    public static final int MAX_COPIES = 3;
    public static final int MAX_DECKS = 20;

    /** Compact decks remain playable; full decks need enough creatures to make their support cards useful. */
    public static int minimumMonsters(int total) {
        return Math.max(4, (total + 1) / 2);
    }

    private final DeckRepository decks;
    private final UserAccountRepository accounts;
    private final UserCardRepository inventory;

    public DeckService(DeckRepository decks, UserAccountRepository accounts, UserCardRepository inventory) {
        this.decks = decks;
        this.accounts = accounts;
        this.inventory = inventory;
    }

    @Transactional(readOnly = true)
    public List<DeckView> list(String username) {
        var saved = decks.findOwned(username);
        var quantities = deckQuantities(username, saved);
        return saved.stream().map(deck -> view(deck, quantities)).toList();
    }

    @Transactional(readOnly = true)
    public DeckForm form(String username, long id) {
        var deck = require(username, id);
        var form = new DeckForm();
        form.setName(deck.getName());
        for (DeckCard entry : deck.getEntries()) form.getCounts().put(entry.getCard().getId(), entry.getQuantity());
        return form;
    }

    @Transactional(readOnly = true)
    public List<OwnedCard> choices(String username, Map<Long, Integer> selected) {
        var result = new ArrayList<OwnedCard>();
        for (UserCard entry : inventory.findCollection(username)) {
            Card card = entry.getCard();
            Integer value = selected.get(card.getId());
            int chosen = value == null ? 0 : Math.max(0, value);
            if (!card.isRetired() || chosen > 0) {
                result.add(new OwnedCard(card, entry.getQuantity(), card.isRetired() ? 0 : Math.min(MAX_COPIES, entry.getQuantity()), chosen));
            }
        }
        return result;
    }

    @Transactional
    public long save(String username, Long id, DeckForm form) {
        if (form.getName() == null || form.getName().isBlank() || form.getName().length() > 48 || form.getCounts() == null) {
            throw new IllegalArgumentException("Enter a name of up to 48 characters and valid card quantities.");
        }
        // Serialize deck changes for one owner, so concurrent creations respect the deck limit.
        var owner = accounts.findForUpdate(username).orElseThrow();
        Deck deck;
        if (id == null) {
            if (decks.countByAccountUsername(username) >= MAX_DECKS) throw new IllegalArgumentException("You can keep up to 20 decks.");
            deck = new Deck(owner, form.getName().strip());
        } else {
            deck = require(username, id);
        }
        var owned = owned(username);
        Map<Card, Integer> quantities = new LinkedHashMap<>();
        int total = 0;
        for (var entry : form.getCounts().entrySet()) {
            Integer quantity = entry.getValue();
            if (quantity == null || quantity == 0) continue;
            UserCard card = owned.get(entry.getKey());
            if (card == null || card.getCard().isRetired() || quantity < 0 || quantity > MAX_COPIES || quantity > card.getQuantity()) {
                throw new IllegalArgumentException("Use only active cards you own, with at most three copies of each.");
            }
            total += quantity;
            if (total > MAX_CARDS) throw new IllegalArgumentException("A deck can hold at most " + MAX_CARDS + " cards.");
            quantities.put(card.getCard(), quantity);
        }
        deck.update(form.getName().strip(), quantities);
        return decks.saveAndFlush(deck).getId();
    }

    @Transactional
    public void delete(String username, long id) {
        accounts.findForUpdate(username).orElseThrow();
        decks.delete(require(username, id));
    }

    @Transactional(readOnly = true)
    public BattleDeck battleDeck(String username, long id) {
        Deck deck = require(username, id);
        DeckView view = view(deck, deckQuantities(username, List.of(deck)));
        if (!view.ready()) throw new IllegalArgumentException(view.getReadyHint());
        List<Card> cards = new ArrayList<>();
        for (var entry : deck.getEntries()) for (int i = 0; i < entry.getQuantity(); i++) cards.add(entry.getCard());
        return new BattleDeck(deck.getName(), List.copyOf(cards));
    }

    private Deck require(String username, long id) {
        return decks.findOwnedById(id, username).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private Map<Long, UserCard> owned(String username) {
        return inventory.findCollection(username).stream().collect(Collectors.toMap(entry -> entry.getCard().getId(), entry -> entry));
    }

    private Map<Long, Integer> deckQuantities(String username, List<Deck> saved) {
        var ids = saved.stream().flatMap(deck -> deck.getEntries().stream())
            .map(entry -> entry.getCard().getId()).distinct().toList();
        if (ids.isEmpty()) return Map.of();
        return inventory.findQuantities(username, ids).stream().collect(Collectors.toMap(
            UserCardRepository.CardQuantity::getCardId, UserCardRepository.CardQuantity::getQuantity));
    }

    private DeckView view(Deck deck, Map<Long, Integer> owned) {
        List<DeckEntry> entries = deck.getEntries().stream()
            .sorted(Comparator.comparingInt((DeckCard entry) -> entry.getCard().getRank()).thenComparing(entry -> entry.getCard().getName()))
            .map(entry -> new DeckEntry(entry.getCard(), entry.getQuantity())).toList();
        int total = entries.stream().mapToInt(DeckEntry::quantity).sum();
        int monsters = entries.stream().filter(e -> !e.card().isSupport()).mapToInt(DeckEntry::quantity).sum();
        boolean ready = monsters >= minimumMonsters(total) && total >= MIN_CARDS && total <= MAX_CARDS && entries.stream().allMatch(entry -> {
            int quantity = owned.getOrDefault(entry.card().getId(), 0);
            return !entry.card().isRetired() && entry.quantity() <= Math.min(MAX_COPIES, quantity);
        });
        int power = entries.stream().filter(e -> !e.card().isSupport()).mapToInt(entry -> entry.card().getRank() * entry.quantity()).sum();
        return new DeckView(deck.getId(), deck.getName(), total, ready, monsters == 0 ? 0 : Math.round(10.0 * power / monsters) / 10.0, entries);
    }

    public record OwnedCard(Card card, int owned, int limit, int selected) {}
    public record DeckEntry(Card card, int quantity) {}
    public record DeckView(long id, String name, int total, boolean ready, double averageLevel, List<DeckEntry> entries) {
        public int getMonsterCount() {
            return entries.stream().filter(entry -> !entry.card().isSupport()).mapToInt(DeckEntry::quantity).sum();
        }
        public int getMaxCards() { return MAX_CARDS; }
        public String getFormatLabel() { return total >= STANDARD_MIN_CARDS ? "Full deck" : "Compact deck"; }
        public String getReadyHint() {
            if (ready) return getFormatLabel() + " · Ready for arena combat.";
            if (total < MIN_CARDS) return "Add " + (MIN_CARDS - total) + " more cards.";
            if (getMonsterCount() < minimumMonsters(total))
                return "Include at least " + minimumMonsters(total) + " monsters in this deck.";
            return "Choose active, owned cards and stay within the " + MAX_CARDS + "-card limit.";
        }
        public List<DeckEntry> getCoverCards() {
            return entries.stream().sorted(Comparator.comparingInt((DeckEntry entry) ->
                entry.card().getAttack() + entry.card().getDefense()).reversed()
                .thenComparing(entry -> entry.card().getName())).limit(3).toList();
        }
        public String getComposition() {
            Map<String, Integer> elements = new TreeMap<>();
            entries.forEach(entry -> elements.merge(entry.card().isSupport() ? entry.card().getTypeLabel() : entry.card().getElementFamilyLabel(), entry.quantity(), Integer::sum));
            return elements.entrySet().stream().map(entry -> entry.getKey() + " " + entry.getValue()).collect(Collectors.joining(" · "));
        }
    }
    public record BattleDeck(String name, List<Card> cards) {}
}
