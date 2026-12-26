package ba.unze.battlecards.service;

import ba.unze.battlecards.model.Card;
import ba.unze.battlecards.model.Pack;
import ba.unze.battlecards.repository.CardRepository;
import ba.unze.battlecards.repository.PackRepository;
import ba.unze.battlecards.repository.UserCardRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.Comparator;
import java.util.List;

@Service
public class PlayerOverviewService {
    private final CardRepository cards;
    private final PackRepository packs;
    private final UserCardRepository inventory;

    public PlayerOverviewService(CardRepository cards, PackRepository packs, UserCardRepository inventory) {
        this.cards = cards;
        this.packs = packs;
        this.inventory = inventory;
    }

    @Transactional(readOnly = true)
    public Overview overview(String username) {
        long total = cards.countActive();
        long unique = inventory.countActiveOwned(username);
        return new Overview(unique, total, inventory.totalCopies(username),
            total == 0 ? 0 : Math.round(100.0 * unique / total),
            packs.findActive().stream().sorted(Comparator.comparing(Pack::getCover).thenComparing(Pack::getId))
                .limit(4).toList(),
            cards.search("", "", "", false, PageRequest.of(0, 4)).getContent());
    }

    public record Overview(long unique, long total, long copies, long percent,
                           List<Pack> featuredPacks, List<Card> featuredCards) {}
}
