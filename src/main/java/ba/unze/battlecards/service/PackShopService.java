package ba.unze.battlecards.service;

import ba.unze.battlecards.model.Card;
import ba.unze.battlecards.model.Pack;
import ba.unze.battlecards.repository.CardRepository;
import ba.unze.battlecards.repository.PackRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class PackShopService {
    private final CardRepository cards;
    private final PackRepository packs;
    private final BoosterDraw boosterDraw;

    public PackShopService(CardRepository cards, PackRepository packs, BoosterDraw boosterDraw) {
        this.cards = cards;
        this.packs = packs;
        this.boosterDraw = boosterDraw;
    }

    @Transactional(readOnly = true)
    public Shop shop() {
        var available = packs.findActive().stream()
            .sorted(Comparator.comparing(Pack::getCover).thenComparing(Pack::getId)).toList();
        var catalogue = cards.findActive();
        var pools = available.stream().collect(Collectors.toMap(Pack::getId,
            pack -> boosterDraw.pool(pack.getCover(), catalogue)));
        return new Shop(available, catalogue, pools, boosterDraw.getOdds(), UUID.randomUUID());
    }

    public Pack requirePack(long id) {
        return packs.findById(id).orElseThrow(() -> new IllegalArgumentException("Paket ne postoji."));
    }

    @Transactional(readOnly = true)
    public Card preview(long id) {
        return cards.findActiveById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    public record Shop(List<Pack> packs, List<Card> cards, Map<Long, BoosterDraw.Pool> pools,
                       List<BoosterDraw.Odds> premiumOdds, UUID purchaseKey) {}
}
