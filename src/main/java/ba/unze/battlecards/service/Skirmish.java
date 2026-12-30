package ba.unze.battlecards.service;

import ba.unze.battlecards.model.Card;
import ba.unze.battlecards.model.MonsterDesign;
import ba.unze.battlecards.model.MonsterDesign.Effect;

import java.util.ArrayList;
import java.util.List;

public final class Skirmish {
    public static final int TEAM_SIZE = 3;
    public static final int BUDGET = 11;

    private Skirmish() {}

    public enum Stance {
        STRIKE("Strike", 100, -100), BALANCED("Balanced", 0, 0), GUARD("Guard", -150, 200);

        private final String label;
        private final int attack;
        private final int defense;
        Stance(String label, int attack, int defense) {
            this.label = label;
            this.attack = attack;
            this.defense = defense;
        }
        public String getLabel() { return label; }
    }

    public record Pick(Card card, Stance stance) {}
    public record Stats(int attack, int defense) {}
    public record Round(Pick player, Pick opponent, Stats playerStats, Stats opponentStats,
                        int playerDamage, int opponentDamage, List<String> effects) {
        public int getOutcome() { return Integer.compare(playerDamage, opponentDamage); }
    }
    public record Result(List<Round> rounds, int playerWins, int opponentWins) {
        public String getTitle() {
            return playerWins == opponentWins ? "Draw" : playerWins > opponentWins ? "You win" : "Rival wins";
        }
    }

    public static Result play(List<Pick> player, List<Pick> opponent) {
        validate(player);
        validate(opponent);
        List<Round> rounds = new ArrayList<>(TEAM_SIZE);
        for (int index = 0; index < TEAM_SIZE; index++) {
            Pick left = player.get(index);
            Pick right = opponent.get(index);
            Round previous = index == 0 ? null : rounds.getLast();
            var effects = new ArrayList<String>();
            int outcome = previous == null ? 0 : previous.getOutcome();
            // Resolve both effects from the same prior-round state before calculating damage.
            Delta leftBuff = resolve(left, right, previous == null ? null : previous.player(), outcome, effects);
            Delta rightBuff = resolve(right, left, previous == null ? null : previous.opponent(), -outcome, effects);
            Stats leftStats = effective(left, leftBuff, rightBuff);
            Stats rightStats = effective(right, rightBuff, leftBuff);
            rounds.add(new Round(left, right, leftStats, rightStats,
                Math.max(0, leftStats.attack - rightStats.defense),
                Math.max(0, rightStats.attack - leftStats.defense), List.copyOf(effects)));
        }
        int wins = (int) rounds.stream().filter(round -> round.getOutcome() > 0).count();
        int losses = (int) rounds.stream().filter(round -> round.getOutcome() < 0).count();
        return new Result(List.copyOf(rounds), wins, losses);
    }

    private static void validate(List<Pick> team) {
        if (team.size() != TEAM_SIZE || team.stream().map(Pick::card).anyMatch(Card::isRetired)
            || team.stream().map(pick -> pick.card.getId()).distinct().count() != TEAM_SIZE) {
            throw new IllegalArgumentException("Choose three different active cards.");
        }
        if (team.stream().mapToInt(pick -> pick.card.getQuickClashRank()).sum() > BUDGET) {
            throw new IllegalArgumentException("Your team's total level cannot exceed " + BUDGET + ".");
        }
    }

    private static Stats effective(Pick pick, Delta own, Delta other) {
        return new Stats(Math.max(0, pick.card.getAttack() + pick.stance.attack + own.attack - other.opponentAttack),
            Math.max(0, pick.card.getDefense() + pick.stance.defense + own.defense - other.opponentDefense));
    }

    private static Delta resolve(Pick self, Pick foe, Pick last, int lastOutcome, List<String> events) {
        Card card = self.card;
        MonsterDesign design = MonsterDesign.legacyOf(card);
        Effect effect = design == null ? Effect.NONE : design.effect();
        int strength = design == null ? 0 : design.strength();
        boolean sameElement = last != null && last.card.getElementFamilyKey().equals(card.getElementFamilyKey());
        Delta delta = switch (effect) {
            case OVERHEAT -> self.stance == Stance.STRIKE ? new Delta(strength, -200, 0, 0) : Delta.NONE;
            case PURSUIT -> lastOutcome > 0 ? Delta.atk(strength) : Delta.NONE;
            case WARD -> self.stance == Stance.GUARD ? Delta.def(strength) : Delta.NONE;
            case ROOT -> sameElement ? Delta.def(strength) : Delta.NONE;
            case KINSHIP -> last != null && last.card.getCreatureType().equals(card.getCreatureType())
                ? Delta.def(strength) : Delta.NONE;
            case CURSE -> foe.card.getQuickClashRank() >= card.getQuickClashRank() ? new Delta(0, 0, strength, 0) : Delta.NONE;
            case EXPOSE -> foe.stance == Stance.GUARD ? new Delta(0, 0, 0, strength) : Delta.NONE;
            case UNDERTOW -> foe.stance == Stance.STRIKE ? Delta.def(strength) : Delta.NONE;
            case FLOW -> switch (foe.stance) {
                case STRIKE -> Delta.def(strength);
                case GUARD -> Delta.atk(strength);
                case BALANCED -> Delta.NONE;
            };
            case VENGEANCE -> lastOutcome < 0 ? Delta.atk(strength) : Delta.NONE;
            default -> Delta.NONE;
        };
        if (delta != Delta.NONE) events.add(card.getName() + " · " + delta.summary());
        if (sameElement && lastOutcome < 0 && MonsterDesign.legacyOf(last.card) != null && MonsterDesign.legacyOf(last.card).effect() == Effect.RALLY) {
            int rally = MonsterDesign.legacyOf(last.card).strength();
            events.add(last.card.getName() + " rallies " + card.getName() + " · +" + rally + " ATK");
            return new Delta(delta.attack + rally, delta.defense, delta.opponentAttack, delta.opponentDefense);
        }
        return delta;
    }

    private record Delta(int attack, int defense, int opponentAttack, int opponentDefense) {
        private static final Delta NONE = new Delta(0, 0, 0, 0);
        static Delta atk(int amount) { return new Delta(amount, 0, 0, 0); }
        static Delta def(int amount) { return new Delta(0, amount, 0, 0); }

        String summary() {
            List<String> values = new ArrayList<>(4);
            if (attack != 0) values.add("%+d ATK".formatted(attack));
            if (defense != 0) values.add("%+d DEF".formatted(defense));
            if (opponentAttack != 0) values.add("opponent −" + opponentAttack + " ATK");
            if (opponentDefense != 0) values.add("opponent −" + opponentDefense + " DEF");
            return String.join(", ", values);
        }
    }
}
