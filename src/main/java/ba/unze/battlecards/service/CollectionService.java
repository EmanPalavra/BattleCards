package ba.unze.battlecards.service;

import ba.unze.battlecards.model.Card;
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
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class CollectionService {
    private final UserAccountRepository accounts;
    private final CardRepository cards;
    private final PackRepository packs;
    private final UserCardRepository inventory;
    private final PackOpeningRepository history;
    private final SecureRandom random = new SecureRandom();

    public CollectionService(UserAccountRepository accounts, CardRepository cards, PackRepository packs,
                             UserCardRepository inventory, PackOpeningRepository history) {
        this.accounts = accounts;
        this.cards = cards;
        this.packs = packs;
        this.inventory = inventory;
        this.history = history;
    }

    @Transactional
    public void claimDailyCoins(String username) {
        UserAccount user = accounts.findForUpdate(username).orElseThrow();
        user.claimDailyCoins();
    }

    @Transactional
    public List<Card> openPack(String username, long packId) {
        // Zaključavamo račun dok se saldo i kolekcija ne ažuriraju, zbog paralelnih otvaranja.
        UserAccount user = accounts.findForUpdate(username).orElseThrow();
        Pack pack = packs.findById(packId).orElseThrow(() -> new IllegalArgumentException("Paket ne postoji."));
        if (pack.isRetired()) {
            throw new IllegalArgumentException("Ovaj paket više nije u prodaji.");
        }
        Map<Rarity, List<Card>> cardsByRarity = cards.findAll().stream()
            .filter(card -> !card.isRetired())
            .collect(Collectors.groupingBy(Card::getRarity));
        if (cardsByRarity.isEmpty()) {
            throw new IllegalArgumentException("Katalog je prazan.");
        }

        user.spend(pack.getPrice());
        int totalWeight = cardsByRarity.keySet().stream().mapToInt(Rarity::getWeight).sum();
        List<Card> drawnCards = new ArrayList<>();
        for (int i = 0; i < pack.getCardCount(); i++) {
            Card card = drawCard(cardsByRarity, totalWeight);
            var ownedCard = inventory.findByAccountIdAndCardId(user.getId(), card.getId());
            if (ownedCard.isPresent()) {
                ownedCard.get().increment();
            } else {
                inventory.save(new UserCard(user, card));
            }
            drawnCards.add(card);
        }

        String cardNames = drawnCards.stream().map(Card::getName).collect(Collectors.joining(", "));
        history.save(new PackOpening(user, pack.getName(), cardNames, pack.getPrice()));
        return drawnCards;
    }

    private Card drawCard(Map<Rarity, List<Card>> cardsByRarity, int totalWeight) {
        // Prvo biramo rijetkost među dostupnim kategorijama, pa nasumičnu karticu iz te kategorije.
        int roll = random.nextInt(totalWeight);
        for (Rarity rarity : Rarity.values()) {
            List<Card> candidates = cardsByRarity.get(rarity);
            if (candidates != null) {
                roll -= rarity.getWeight();
                if (roll < 0) {
                    return candidates.get(random.nextInt(candidates.size()));
                }
            }
        }
        throw new IllegalStateException("Nije moguće izvući karticu.");
    }
}
