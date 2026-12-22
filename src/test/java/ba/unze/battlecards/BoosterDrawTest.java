package ba.unze.battlecards;

import ba.unze.battlecards.model.Card;
import ba.unze.battlecards.model.CardDesign;
import ba.unze.battlecards.model.PackCover;
import ba.unze.battlecards.model.Rarity;
import ba.unze.battlecards.service.BoosterDraw;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class BoosterDrawTest {
    private static final int OPENINGS = 100_000;
    private static final String DEFAULT_WEIGHTS = "7000,1700,800,300,165,35";

    @Test
    void eachBoosterMatchesItsSlotOddsAndCardWeights() throws IOException {
        var draw = new BoosterDraw(DEFAULT_WEIGHTS);
        var cards = catalogue();
        assertEquals(70, cards.size());
        var encountered = new HashSet<Card>();
        var distinctPools = new HashSet<Map<Card, Integer>>();

        for (PackCover cover : PackCover.values()) {
            var pool = draw.pool(cover, cards);
            assertTrue(pool.missingTiers(5).isEmpty(), cover.name());
            Map<Card, Integer> weights = new HashMap<>();
            var totals = new EnumMap<Rarity, Integer>(Rarity.class);
            for (var entry : pool.getEntries()) {
                CardDesign design = CardDesign.of(entry.card());
                if (entry.exclusive()) assertTrue(design.exclusive().contains(cover));
                if (entry.featured()) assertEquals(12, entry.weight());
                totals.merge(entry.card().getRarity(), entry.weight(), Integer::sum);
                weights.put(entry.card(), entry.weight());
            }
            assertTrue(pool.getEntries().stream().anyMatch(entry -> entry.featured()
                && entry.card().getRarity().ordinal() >= Rarity.ULTRA_RARE.ordinal()), cover.name());
            assertTrue(distinctPools.add(weights), "Repeated weight distribution for " + cover);

            Random random = new Random(3500 + cover.ordinal());
            Map<Card, Integer> pulls = new HashMap<>();
            var premium = new EnumMap<Rarity, Integer>(Rarity.class);
            for (int opening = 0; opening < OPENINGS; opening++) {
                List<Card> hand = pool.draw(random, 5);
                assertEquals(5, hand.size());
                for (int slot = 0; slot < hand.size(); slot++) {
                    Card card = hand.get(slot);
                    assertTrue(weights.containsKey(card));
                    assertEquals(slot < 4, card.getRarity() == Rarity.COMMON);
                    pulls.merge(card, 1, Integer::sum);
                }
                premium.merge(hand.getLast().getRarity(), 1, Integer::sum);
            }

            for (var odd : draw.getOdds()) {
                withinVariance(premium.getOrDefault(odd.rarity(), 0), OPENINGS, odd.weight() / 10_000.0,
                    cover + " " + odd.rarity());
            }
            for (var entry : pool.getEntries()) {
                Card card = entry.card();
                int slots = card.getRarity() == Rarity.COMMON ? 4 * OPENINGS : premium.get(card.getRarity());
                withinVariance(pulls.getOrDefault(card, 0), slots,
                    (double) entry.weight() / totals.get(card.getRarity()), cover + " " + card.getName());
            }
            encountered.addAll(pulls.keySet());
            System.out.printf("%s (%d eligible cards): %s%n", cover, weights.size(), premium);
        }
        assertTrue(encountered.containsAll(cards), "Every active card must be obtainable");
    }

    @Test
    void missingPremiumTierBlocksDrawWithoutRedistributingItsOdds() throws IOException {
        var draw = new BoosterDraw(DEFAULT_WEIGHTS);
        var available = catalogue().stream().filter(card -> card.getRarity() != Rarity.ASTRAL_RARE).toList();
        var pool = draw.pool(PackCover.EMBER, available);
        assertEquals(List.of(Rarity.ASTRAL_RARE), pool.missingTiers(5));
        assertThrows(IllegalArgumentException.class, () -> pool.draw(new Random(12), 5));
        assertThrows(IllegalArgumentException.class, () -> new BoosterDraw("7000,1700,800,300,165,34"));
    }

    private static List<Card> catalogue() throws IOException {
        var base = new ClassPathResource("starter-cards.txt").getContentAsString(StandardCharsets.UTF_8);
        var expansion = new ClassPathResource("expansion-cards.txt").getContentAsString(StandardCharsets.UTF_8);
        var records = Stream.concat(base.lines(), expansion.lines()).filter(row -> !row.isBlank()).toList();
        return IntStream.rangeClosed(6, Card.LAST_ART_INDEX).mapToObj(index -> {
            var design = CardDesign.of(index);
            String[] fields = records.get(index - 6).split("\\|", 5);
            assertEquals(design.name(), fields[0]);
            return new Card(fields[0], fields[1], design.rarity(),
                Integer.parseInt(fields[2]), Integer.parseInt(fields[3]), fields[4], index);
        }).toList();
    }

    private static void withinVariance(int observed, int count, double probability, String label) {
        double expected = count * probability;
        double tolerance = Math.max(12, 6 * Math.sqrt(expected * (1 - probability)));
        assertEquals(expected, observed, tolerance, label);
    }
}
