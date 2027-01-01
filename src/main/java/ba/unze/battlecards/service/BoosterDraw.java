package ba.unze.battlecards.service;

import ba.unze.battlecards.model.Card;
import ba.unze.battlecards.model.CardDesign;
import ba.unze.battlecards.model.PackCover;
import ba.unze.battlecards.model.Rarity;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;
import java.util.stream.IntStream;

@Component
public class BoosterDraw {
    private static final int BASIS_POINTS = 10_000;
    private final List<Odds> odds;

    public BoosterDraw(@Value("${battlecards.boosters.premium-weights:7000,1700,800,300,165,35}") String weights) {
        String[] values = weights.split(",", -1);
        Rarity[] tiers = Rarity.values();
        if (values.length != tiers.length - 1) throw new IllegalArgumentException("Supply six premium weights.");
        this.odds = IntStream.range(0, values.length)
            .mapToObj(i -> new Odds(tiers[i + 1], Integer.parseInt(values[i].strip())))
            .toList();
        if (odds.stream().anyMatch(odd -> odd.weight < 0 || odd.weight > BASIS_POINTS)
                || odds.stream().mapToInt(Odds::weight).sum() != BASIS_POINTS) {
            throw new IllegalArgumentException("Premium weights must be nonnegative and sum to 10000.");
        }
    }

    public List<Odds> getOdds() { return odds; }

    public Pool pool(PackCover cover, List<Card> cards) {
        Map<Rarity, List<Entry>> candidates = new EnumMap<>(Rarity.class);
        for (Card card : cards) {
            int weight = cover.weight(card);
            if (weight == 0) continue;
            CardDesign design = CardDesign.of(card);
            candidates.computeIfAbsent(card.getRarity(), ignored -> new ArrayList<>())
                .add(new Entry(card, weight, design != null && !design.exclusive().isEmpty(),
                    design != null && design.artIndex() == cover.getFeaturedArtIndex()));
        }
        return new Pool(odds, candidates);
    }

    public record Odds(Rarity rarity, int weight) {
        public String getPercent() { return BigDecimal.valueOf(weight, 2).stripTrailingZeros().toPlainString(); }
    }

    public record Entry(Card card, int weight, boolean exclusive, boolean featured) {
        public String getAffinity() {
            if (card.getDesignIndex() != null && card.getDesignIndex() >= Card.FIRST_MAJOR_EXPANSION_ART_INDEX) return "Related";
            return switch (weight) {
                case 12 -> "Featured";
                case 8 -> "Related";
                case 4 -> "General";
                default -> "Cross-theme";
            };
        }
    }

    public static final class Pool {
        private final List<Odds> odds;
        private final Map<Rarity, List<Entry>> candidates;
        private final Map<Rarity, Integer> totals = new EnumMap<>(Rarity.class);

        private Pool(List<Odds> odds, Map<Rarity, List<Entry>> candidates) {
            this.odds = odds;
            this.candidates = candidates;
            candidates.forEach((tier, entries) -> totals.put(tier, entries.stream().mapToInt(Entry::weight).sum()));
        }

        public List<Entry> getEntries() {
            return candidates.values().stream().flatMap(List::stream)
                .filter(entry -> entry.card.getRarity() == Rarity.COMMON || odds.stream().anyMatch(
                    odd -> odd.rarity == entry.card.getRarity() && odd.weight > 0))
                .toList();
        }

        public List<Rarity> missingTiers(int count) {
            List<Rarity> missing = new ArrayList<>();
            if (count > 1 && !totals.containsKey(Rarity.COMMON)) missing.add(Rarity.COMMON);
            odds.stream().filter(odd -> odd.weight > 0 && !totals.containsKey(odd.rarity))
                .map(Odds::rarity).forEach(missing::add);
            return missing;
        }

        public List<Card> draw(RandomGenerator random, int count) {
            if (count < 1 || !missingTiers(count).isEmpty()) {
                throw new IllegalArgumentException("This booster is temporarily unavailable because its card pool is incomplete.");
            }
            List<Card> cards = new ArrayList<>(count);
            // The last slot is premium; the rarity roll is separate from the weighted card roll.
            for (int slot = 1; slot < count; slot++) cards.add(drawCard(random, Rarity.COMMON));
            cards.add(drawCard(random, drawRarity(random)));
            return cards;
        }

        private Rarity drawRarity(RandomGenerator random) {
            int roll = random.nextInt(BASIS_POINTS);
            for (Odds odd : odds) {
                roll -= odd.weight;
                if (roll < 0) return odd.rarity;
            }
            throw new IllegalStateException("Invalid premium weights.");
        }

        private Card drawCard(RandomGenerator random, Rarity rarity) {
            int roll = random.nextInt(totals.get(rarity));
            for (Entry entry : candidates.get(rarity)) {
                roll -= entry.weight;
                if (roll < 0) return entry.card;
            }
            throw new IllegalStateException("Invalid card weights.");
        }
    }
}
