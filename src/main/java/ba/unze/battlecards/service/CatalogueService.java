package ba.unze.battlecards.service;

import ba.unze.battlecards.model.Card;
import ba.unze.battlecards.model.ArenaTactic;
import ba.unze.battlecards.model.Rarity;
import ba.unze.battlecards.repository.CardRepository;
import ba.unze.battlecards.repository.UserCardRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

@Service
public class CatalogueService {
    private static final Comparator<Card> LEVEL_ORDER = Comparator
        .comparingInt((Card card) -> !card.isSupport() ? 0 : "MAGIC".equals(card.getCardType()) ? 1 : 2)
        .thenComparing(Comparator.comparingInt(Card::getLevel).reversed())
        .thenComparing(Card::getRarity, Comparator.reverseOrder())
        .thenComparing(Card::getName, String.CASE_INSENSITIVE_ORDER)
        .thenComparing(Card::getId);

    private final CardRepository cards;
    private final UserCardRepository inventory;

    public CatalogueService(CardRepository cards, UserCardRepository inventory) {
        this.cards = cards;
        this.inventory = inventory;
    }

    @Transactional(readOnly = true)
    public Catalogue catalogue(String username, String query, String rarity, String element, String type, int page) {
        String q = query.strip();
        String selectedRarity = normalizeRarity(rarity);
        String selectedElement = Card.elementFamilyKey(element);
        String selectedType = List.of("MONSTER","MAGIC","TRAP").contains(type) ? type : "";
        // Derive the database filter from the stable tactic registry, so new support cards
        // cannot disappear from catalogue filters when a set expands.
        List<String> tacticKeys = java.util.Arrays.stream(ArenaTactic.values())
            .filter(t -> t.getKind().name().equals(selectedType)).map(Enum::name).toList();
        final List<String> keys = tacticKeys.isEmpty() ? List.of("__NONE__") : tacticKeys;
        var ordered = cards.searchTyped(q.toLowerCase(Locale.ROOT), selectedRarity, selectedElement,
                false, selectedType, keys, Pageable.unpaged())
            .getContent().stream().sorted(LEVEL_ORDER).toList();
        var result = PageSupport.slice(ordered, page, 24);
        var ids = result.getContent().stream().map(Card::getId).toList();
        var owned = ids.isEmpty() ? Map.<Long, Integer>of()
            : inventory.findQuantities(username, ids).stream().collect(Collectors.toMap(
                UserCardRepository.CardQuantity::getCardId, UserCardRepository.CardQuantity::getQuantity));
        var elements = new TreeMap<String, String>();
        for (String value : cards.findActiveElements()) {
            elements.putIfAbsent(Card.elementFamilyKey(value), Card.elementFamilyLabel(value));
        }
        return new Catalogue(result, owned, elements, q, selectedRarity, selectedElement, selectedType);
    }

    @Transactional(readOnly = true)
    public Comparison comparison(Long attacker, Long defender) {
        var available = cards.findActive().stream().filter(c -> !c.isSupport()).toList();
        if (attacker == null || defender == null) {
            return new Comparison(available, null, null, 0, null, null);
        }
        var attacking = cards.findActiveById(attacker).orElse(null);
        var defending = cards.findActiveById(defender).orElse(null);
        if (attacking == null || defending == null || attacking.isSupport() || defending.isSupport()) {
            return new Comparison(available, null, null, 0, null, "Choose two cards from the current catalogue.");
        }
        int difference = attacking.getAttack() - defending.getDefense();
        String result = difference > 0 ? "Attack breaks through" : difference < 0 ? "Defense holds" : "Stalemate";
        return new Comparison(available, attacking, defending, Math.abs(difference), result, null);
    }

    private static String normalizeRarity(String rarity) {
        if (rarity.isBlank()) return "";
        try {
            return Rarity.valueOf(rarity).name();
        } catch (IllegalArgumentException ignored) {
            return rarity;
        }
    }

    public record Catalogue(Page<Card> page, Map<Long, Integer> owned, Map<String, String> elements,
                            String query, String rarity, String element, String type) {}
    public record Comparison(List<Card> cards, Card attacker, Card defender, int difference,
                             String result, String error) {}
}
