package ba.unze.battlecards.service;

import ba.unze.battlecards.model.Card;
import ba.unze.battlecards.model.Pack;
import ba.unze.battlecards.model.Rarity;
import ba.unze.battlecards.model.UserAccount;
import ba.unze.battlecards.model.UserCard;
import ba.unze.battlecards.repository.CardRepository;
import ba.unze.battlecards.repository.PackRepository;
import ba.unze.battlecards.repository.UserCardRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class CollectionAlbumService {
    private final CardRepository cards;
    private final PackRepository packs;
    private final UserCardRepository inventory;
    private final CollectionService collection;
    private final BoosterDraw boosterDraw;

    public CollectionAlbumService(CardRepository cards, PackRepository packs, UserCardRepository inventory,
                                  CollectionService collection, BoosterDraw boosterDraw) {
        this.cards = cards;
        this.packs = packs;
        this.inventory = inventory;
        this.collection = collection;
        this.boosterDraw = boosterDraw;
    }

    @Transactional(readOnly = true)
    public Album album(UserAccount user) {
        var entries = inventory.findCollection(user.getUsername());
        var catalogue = cards.findActiveOrOwned(user.getUsername());
        var quantities = entries.stream().collect(Collectors.toMap(entry -> entry.getCard().getId(), UserCard::getQuantity));
        Map<Long, List<Pack>> packSources = new HashMap<>();
        var available = packs.findActive().stream()
            .sorted(Comparator.comparing(Pack::getCover).thenComparing(Pack::getName)).toList();
        for (Pack pack : available) {
            var pool = boosterDraw.pool(pack.getCover(), catalogue);
            if (pack.getCardCount() < 1 || !pool.missingTiers(pack.getCardCount()).isEmpty()) continue;
            for (var entry : pool.getEntries()) {
                Card card = entry.card();
                if (quantities.containsKey(card.getId()) ||
                    (pack.getCardCount() == 1 && card.getRarity() == Rarity.COMMON)) continue;
                packSources.computeIfAbsent(card.getId(), ignored -> new ArrayList<>()).add(pack);
            }
        }
        var bySet = catalogue.stream()
            .sorted(Comparator.comparingInt(Card::getArtIndex).thenComparing(Card::getName))
            .collect(Collectors.groupingBy(Card::getSetCode, TreeMap::new, Collectors.mapping(
                card -> new AlbumCard(card, quantities.getOrDefault(card.getId(), 0),
                    packSources.getOrDefault(card.getId(), List.of())), Collectors.toList())));
        var sets = bySet.entrySet().stream().map(set -> new AlbumSet(set.getKey(), set.getValue())).toList();
        var milestones = collection.milestones(user, entries.stream().map(UserCard::getCard).toList(), catalogue);
        return new Album(entries, sets, milestones);
    }

    public record Album(List<UserCard> entries, List<AlbumSet> sets,
                        List<CollectionService.MilestoneProgress> milestones) {}
    public record AlbumCard(Card card, int quantity, List<Pack> sources) {}
    public record AlbumSet(String code, List<AlbumCard> cards) {
        public String getName() {
            return switch (code) {
                case "FE" -> "First Edition";
                case "FE-X" -> "First Edition Expansion";
                case "FE-II" -> "First Major Expansion";
                case "ARC" -> "Arcane Arsenal";
                case "OR" -> "Origins";
                default -> code;
            };
        }
        public long getCollected() { return cards.stream().filter(entry -> entry.quantity() > 0).count(); }
        public boolean isArchived() { return cards.stream().allMatch(entry -> entry.card().isRetired()); }
    }
}
