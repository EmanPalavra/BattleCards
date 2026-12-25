import ba.unze.battlecards.model.Card;
import ba.unze.battlecards.model.CardDesign;
import ba.unze.battlecards.model.MonsterDesign;
import ba.unze.battlecards.model.MonsterDesign.Effect;
import ba.unze.battlecards.model.Rarity;
import ba.unze.battlecards.service.Skirmish;
import ba.unze.battlecards.service.Skirmish.Pick;
import ba.unze.battlecards.service.Skirmish.Round;
import ba.unze.battlecards.service.Skirmish.Stance;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.function.Predicate;

// Run with the application's Maven test classpath. Put a historical monster-balance.txt
// first on that classpath to repeat the same samples with the prior inventory.
class TideBalanceSimulation {
    private static final int MATCHES = 10_000;
    private static final Stance[] STANCES = Stance.values();

    public static void main(String[] args) {
        var cards = MonsterDesign.inventory().stream().filter(design -> design.artIndex() >= 6)
            .map(design -> new SimulationCard(design, design.effect())).toList();
        var tide = pool(cards, card -> card.getElement().equals("Tide"));
        var rivals = pool(cards, card -> !card.getElement().equals("Tide"));
        printLevelBudgets(cards);
        var rounds = new LinkedHashMap<String, Tally>();
        var effects = new LinkedHashMap<String, EffectTally>();

        for (String family : List.of("Ember", "Hollow", "Ironwood")) {
            compare(family, tide, pool(cards, card -> card.getElement().equals(family)), null, null, rounds, effects);
        }
        compare("Tide attack / rival defense", tide, rivals, Stance.STRIKE, Stance.GUARD, rounds, effects);
        compare("Tide defense / rival attack", tide, rivals, Stance.GUARD, Stance.STRIKE, rounds, effects);
        compare("Tide Common/Rare / rival Super Rare+", pool(tide, TideBalanceSimulation::lowRarity),
            pool(rivals, Predicate.not(TideBalanceSimulation::lowRarity)), null, null, rounds, effects);
        compare("Tide Super Rare+ / rival Common/Rare", pool(tide, Predicate.not(TideBalanceSimulation::lowRarity)),
            pool(rivals, TideBalanceSimulation::lowRarity), null, null, rounds, effects);
        compare("Mixed Tide-led / mixed rivals", tide, rivals, null, null, rounds, effects);
        rounds.forEach(Tally::printEntry);
        effects.forEach(EffectTally::printEntry);
        printOpeningRounds(tide, cards);
    }

    private static void printOpeningRounds(List<SimulationCard> tide, List<SimulationCard> cards) {
        var equalLevelLowRarity = new Tally();
        var equalLevelHighRarity = new Tally();
        for (SimulationCard card : tide) {
            var peers = new Tally();
            for (SimulationCard opponent : cards) {
                var support = cards.stream().filter(ally -> ally.getRank() == 1 && ally != card && ally != opponent)
                    .limit(2).map(ally -> new Pick(ally, Stance.BALANCED)).toList();
                for (Stance self : STANCES) {
                    for (Stance foe : STANCES) {
                        var round = Skirmish.play(List.of(new Pick(card, self), support.get(0), support.get(1)),
                            List.of(new Pick(opponent, foe), support.get(0), support.get(1))).rounds().getFirst();
                        if (card.getRank() != opponent.getRank() || card == opponent) continue;
                        int margin = round.playerDamage() - round.opponentDamage();
                        peers.add(round.getOutcome(), margin);
                        if (lowRarity(card) && !lowRarity(opponent)) {
                            equalLevelLowRarity.add(round.getOutcome(), margin);
                        } else if (!lowRarity(card) && lowRarity(opponent)) {
                            equalLevelHighRarity.add(round.getOutcome(), margin);
                        }
                    }
                }
            }
            peers.print(card.getName() + " equal-level opener");
        }
        equalLevelLowRarity.print("Common/Rare Tide vs Super Rare+ equal-level opener");
        equalLevelHighRarity.print("Super Rare+ Tide vs Common/Rare equal-level opener");
    }

    private static void printLevelBudgets(List<SimulationCard> cards) {
        for (int level = 1; level <= 6; level++) {
            int rank = level;
            var totals = cards.stream().filter(card -> card.getRank() == rank)
                .mapToInt(card -> card.getAttack() + card.getDefense()).summaryStatistics();
            System.out.printf(Locale.ROOT, "Level %d n=%d min=%d mean=%.0f max=%d%n",
                level, totals.getCount(), totals.getMin(), totals.getAverage(), totals.getMax());
        }
    }

    private static void compare(String label, List<SimulationCard> left, List<SimulationCard> right,
                                Stance leftStance, Stance rightStance, Map<String, Tally> rounds,
                                Map<String, EffectTally> effects) {
        boolean mixed = label.startsWith("Mixed");
        Random random = new Random(420_771);
        var matches = new Tally();
        for (int sample = 0; sample < MATCHES; sample++) {
            var tide = lineup(left, mixed ? right : left, leftStance, random);
            var rival = lineup(right, right, rightStance, random);
            var match = Skirmish.play(tide, rival);
            int margin = 0;
            for (int slot = 0; slot < match.rounds().size(); slot++) {
                Round round = match.rounds().get(slot);
                int roundMargin = round.playerDamage() - round.opponentDamage();
                margin += roundMargin;
                rounds.computeIfAbsent(round.player().stance() + "/" + round.opponent().stance(), key -> new Tally())
                    .add(round.getOutcome(), roundMargin);
                String rank = round.player().card().getRank() == round.opponent().card().getRank()
                    ? "Equal level" : "Different levels";
                rounds.computeIfAbsent(rank, key -> new Tally()).add(round.getOutcome(), roundMargin);
                var card = (SimulationCard) round.player().card();
                if (card.getElement().equals("Tide")) {
                    effects.computeIfAbsent(card.getName(), key -> new EffectTally())
                        .add(card, slot, tide, rival, match);
                }
            }
            matches.add(Integer.compare(match.playerWins(), match.opponentWins()), margin);
        }
        matches.print(label);
    }

    private static List<Pick> lineup(List<SimulationCard> lead, List<SimulationCard> support,
                                     Stance fixed, Random random) {
        SimulationCard first, second, third;
        do {
            first = lead.get(random.nextInt(lead.size()));
            second = support.get(random.nextInt(support.size()));
            third = support.get(random.nextInt(support.size()));
        } while (first == second || first == third || second == third
            || first.getRank() + second.getRank() + third.getRank() > Skirmish.BUDGET);
        return List.of(pick(first, fixed, random), pick(second, fixed, random), pick(third, fixed, random));
    }

    private static Pick pick(SimulationCard card, Stance fixed, Random random) {
        return new Pick(card, fixed == null ? STANCES[random.nextInt(STANCES.length)] : fixed);
    }

    private static boolean lowRarity(Card card) {
        return card.getRarity() == Rarity.COMMON || card.getRarity() == Rarity.RARE;
    }

    private static List<SimulationCard> pool(List<SimulationCard> cards, Predicate<SimulationCard> filter) {
        return cards.stream().filter(filter).toList();
    }

    private static String family(int index) {
        return switch (index) {
            case 66, 70, 74 -> "Ember";
            case 67, 71, 75 -> "Tide";
            case 68, 73 -> "Ironwood";
            case 69, 72 -> "Hollow";
            default -> index < 21 ? "Ember" : index < 36 ? "Tide" : index < 51 ? "Hollow" : "Ironwood";
        };
    }

    private static class SimulationCard extends Card {
        final MonsterDesign design;
        final Effect effect;

        SimulationCard(MonsterDesign design, Effect effect) {
            super(design.name(), family(design.artIndex()), CardDesign.of(design.artIndex()).rarity(),
                design.attack(), design.defense(), "Simulation fixture", design.artIndex());
            this.design = design;
            this.effect = effect;
        }

        @Override public Long getId() { return (long) design.artIndex() + 1; }
        @Override public Effect getEffect() { return effect; }
        @Override public int getEffectStrength() { return effect == Effect.NONE ? 0 : design.strength(); }
    }

    private static final class Tally {
        int wins, draws, losses;
        long margin;

        void add(int outcome, int score) {
            if (outcome > 0) wins++;
            else if (outcome < 0) losses++;
            else draws++;
            margin += score;
        }

        int total() { return wins + draws + losses; }
        double winRate() { return 100.0 * wins / total(); }

        void print(String label) {
            System.out.printf(Locale.ROOT, "%s | %d | %.2f%% | %.2f%% | %.2f%% | %+.1f%n",
                label, total(), winRate(), 100.0 * draws / total(), 100.0 * losses / total(),
                (double) margin / total());
        }

        static void printEntry(String label, Tally tally) { tally.print(label); }
    }

    private static final class EffectTally {
        final Tally active = new Tally();
        int activations, opportunities, winSwing, lossSwing;
        long marginSwing;

        void add(SimulationCard card, int slot, List<Pick> player, List<Pick> rival, Skirmish.Result match) {
            Round round = match.rounds().get(slot);
            active.add(round.getOutcome(), round.playerDamage() - round.opponentDamage());
            if (card.effect == Effect.NONE) return;
            opportunities++;
            int affectedSlot = card.effect == Effect.RALLY ? slot + 1 : slot;
            if (affectedSlot >= Skirmish.TEAM_SIZE) return;
            String event = card.getName() + (card.effect == Effect.RALLY ? " rallies " : " · ");
            Round affected = match.rounds().get(affectedSlot);
            if (affected.effects().stream().noneMatch(text -> text.startsWith(event))) return;
            var withoutEffect = new ArrayList<>(player);
            withoutEffect.set(slot, new Pick(new SimulationCard(card.design, Effect.NONE), round.player().stance()));
            Round counterfactual = Skirmish.play(withoutEffect, rival).rounds().get(affectedSlot);
            activations++;
            winSwing += (affected.getOutcome() > 0 ? 1 : 0) - (counterfactual.getOutcome() > 0 ? 1 : 0);
            lossSwing += (counterfactual.getOutcome() < 0 ? 1 : 0) - (affected.getOutcome() < 0 ? 1 : 0);
            marginSwing += affected.playerDamage() - affected.opponentDamage()
                - counterfactual.playerDamage() + counterfactual.opponentDamage();
        }

        static void printEntry(String name, EffectTally tally) {
            tally.active.print(name);
            if (tally.opportunities == 0) return;
            System.out.printf(Locale.ROOT, "  effect | %d/%d (%.2f%%) | win %+.2f pp | losses avoided %+.2f pp | margin %+.1f%n",
                tally.activations, tally.opportunities, 100.0 * tally.activations / tally.opportunities,
                100.0 * tally.winSwing / tally.opportunities, 100.0 * tally.lossSwing / tally.opportunities,
                (double) tally.marginSwing / tally.opportunities);
        }
    }
}
