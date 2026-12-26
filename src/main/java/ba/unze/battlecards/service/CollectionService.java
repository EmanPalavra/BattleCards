package ba.unze.battlecards.service;

import ba.unze.battlecards.model.Card;
import ba.unze.battlecards.model.CardDesign;
import ba.unze.battlecards.model.CollectionMilestone;
import ba.unze.battlecards.model.Pack;
import ba.unze.battlecards.model.PackOpening;
import ba.unze.battlecards.model.Rarity;
import ba.unze.battlecards.model.UserAccount;
import ba.unze.battlecards.model.UserCard;
import ba.unze.battlecards.repository.CardRepository;
import ba.unze.battlecards.repository.PackOpeningRepository;
import ba.unze.battlecards.repository.PackRepository;
import ba.unze.battlecards.repository.UserAccountRepository;
import ba.unze.battlecards.repository.UserCardRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.HashSet;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class CollectionService {
    private final UserAccountRepository accounts;
    private final CardRepository cards;
    private final PackRepository packs;
    private final UserCardRepository inventory;
    private final PackOpeningRepository history;
    private final BoosterDraw boosterDraw;
    private final SecureRandom random = new SecureRandom();

    public CollectionService(UserAccountRepository accounts, CardRepository cards, PackRepository packs,
                             UserCardRepository inventory, PackOpeningRepository history, BoosterDraw boosterDraw) {
        this.accounts = accounts;
        this.cards = cards;
        this.packs = packs;
        this.inventory = inventory;
        this.history = history;
        this.boosterDraw = boosterDraw;
    }

    @Transactional
    public void claimDailyCoins(String username) {
        UserAccount user = accounts.findForUpdate(username).orElseThrow();
        user.claimDailyCoins();
    }

    @Transactional
    public OpeningResult openPack(String username, long packId, UUID requestKey) {
        // Zaključavamo račun dok se saldo i kolekcija ne ažuriraju, zbog paralelnih otvaranja.
        UserAccount user = accounts.findForUpdate(username).orElseThrow();
        if (history.existsByAccountIdAndRequestKey(user.getId(), requestKey)) {
            throw new IllegalArgumentException("This purchase was already processed. Check your opening history.");
        }
        Pack pack = packs.findById(packId).orElseThrow(() -> new IllegalArgumentException("Paket ne postoji."));
        if (pack.isRetired()) {
            throw new IllegalArgumentException("Ovaj paket više nije u prodaji.");
        }
        var catalogue = cards.findActive();
        List<Card> drawnCards = boosterDraw.pool(pack.getCover(), catalogue).draw(random, pack.getCardCount());
        user.spend(pack.getPrice());
        var owned = inventory.findCollection(username).stream()
            .collect(Collectors.toMap(entry -> entry.getCard().getId(), entry -> entry));
        List<Pull> pulls = new ArrayList<>(drawnCards.size());
        for (Card card : drawnCards) {
            var ownedCard = owned.get(card.getId());
            boolean newCard = ownedCard == null;
            if (newCard) {
                ownedCard = inventory.save(new UserCard(user, card));
                owned.put(card.getId(), ownedCard);
            } else {
                ownedCard.increment();
            }
            pulls.add(new Pull(card, newCard, ownedCard.getQuantity()));
        }

        var rewards = milestones(user, owned.values().stream().map(UserCard::getCard).toList(), catalogue).stream()
            .filter(MilestoneProgress::isComplete)
            .map(MilestoneProgress::milestone)
            .filter(user::awardMilestone)
            .toList();
        // The opening and its ordered pull snapshots commit with the wallet and collection.
        history.save(new PackOpening(user, pack.getName(), drawnCards, pack.getPrice(), requestKey));
        return new OpeningResult(List.copyOf(pulls), rewards);
    }

    public List<MilestoneProgress> milestones(UserAccount user, List<Card> owned, List<Card> catalogue) {
        int activeCount = (int) owned.stream().filter(card -> !card.isRetired()).count();
        int astral = owned.stream().anyMatch(card -> card.getRarity() == Rarity.ASTRAL_RARE) ? 1 : 0;
        var editionIds = new HashSet<Long>();
        for (Card card : catalogue) {
            if (!card.isRetired() && card.getDesignIndex() != null && card.getDesignIndex() >= 6
                && CardDesign.of(card) != null) editionIds.add(card.getId());
        }
        int editionOwned = (int) owned.stream().filter(card -> editionIds.contains(card.getId())).count();
        return List.of(
            progress(user, CollectionMilestone.TEN_CARDS, activeCount, 10),
            progress(user, CollectionMilestone.THIRTY_FIVE_CARDS, activeCount, 35),
            progress(user, CollectionMilestone.FIRST_ASTRAL, astral, 1),
            progress(user, CollectionMilestone.FIRST_EDITION, editionOwned, editionIds.size())
        );
    }

    private static MilestoneProgress progress(UserAccount user, CollectionMilestone milestone, int count, int goal) {
        return new MilestoneProgress(milestone, Math.min(count, goal), goal, user.hasMilestone(milestone));
    }

    public record Pull(Card card, boolean newCard, int copies) {}
    public record OpeningResult(List<Pull> pulls, List<CollectionMilestone> rewards) {
        public long getNewCount() { return pulls.stream().filter(Pull::newCard).count(); }
    }
    public record MilestoneProgress(CollectionMilestone milestone, int count, int goal, boolean awarded) {
        public boolean isComplete() { return goal > 0 && count >= goal; }
    }
}
