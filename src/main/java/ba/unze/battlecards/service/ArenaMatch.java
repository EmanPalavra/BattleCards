package ba.unze.battlecards.service;

import ba.unze.battlecards.model.Card;
import ba.unze.battlecards.model.MonsterDesign.Effect;

import java.util.*;

/**
 * Server-authoritative, turn-based lane combat. A match holds a snapshot of the saved deck,
 * so editing a deck while a duel is in progress cannot alter the current battle.
 */
public final class ArenaMatch {
    public static final int CORE = 4800;
    public static final int LANES = 3;
    public static final int MAX_ROUNDS = 24;
    public static final int MAX_ENERGY = 7;
    private static final int HAND_LIMIT = 6;

    public enum Stance { STRIKE, GUARD }
    public enum Action { DEPLOY, STRIKE, SWITCH, END_TURN, CONCEDE }
    public enum Outcome { ACTIVE, VICTORY, DEFEAT, DRAW }

    private final Side player;
    private final Side rival;
    private final String deckName;
    private final String rivalName;
    private final Deque<String> log = new ArrayDeque<>();
    private final String matchId = UUID.randomUUID().toString();
    private int round = 1;
    private long revision;
    private boolean deployPhase = true;
    private boolean deployed;
    private Outcome outcome = Outcome.ACTIVE;

    public ArenaMatch(String deckName, List<Card> cards, String rivalName, List<Card> enemies, Random random) {
        if (cards.size() < DeckService.MIN_CARDS || enemies.size() < DeckService.MIN_CARDS
            || cards.size() > DeckService.MAX_CARDS || enemies.size() > DeckService.MAX_CARDS
            || cards.stream().anyMatch(Card::isRetired) || enemies.stream().anyMatch(Card::isRetired)) {
            throw new IllegalArgumentException("Both sides need a battle-ready deck.");
        }
        player = new Side("You", cards, random);
        rival = new Side(rivalName, enemies, random);
        this.deckName = deckName;
        this.rivalName = rivalName;
        for (int i = 0; i < 3; i++) {
            draw(player);
            draw(rival);
        }
        begin(player);
        add("Round 1 begins. Deploy a creature to control a lane.");
    }

    public synchronized void act(String id, long expected, Action action, int lane, int handIndex, Stance stance) {
        if (!matchId.equals(id) || revision != expected) throw new IllegalArgumentException("The arena has changed. Use the latest battle state.");
        if (outcome != Outcome.ACTIVE) throw new IllegalArgumentException("This battle has ended.");
        switch (action) {
            case DEPLOY -> {
                if (!deployPhase || deployed) throw new IllegalArgumentException("You can deploy one creature before striking each round.");
                deploy(player, lane, handIndex, stance);
                deployed = true;
            }
            case STRIKE -> {
                checkLane(lane);
                Unit unit = player.field[lane];
                if (unit == null || !unit.ready || unit.stance != Stance.STRIKE) throw new IllegalArgumentException("Choose a ready creature in Strike stance.");
                deployPhase = false;
                strike(player, rival, lane);
                finishIfNeeded();
            }
            case SWITCH -> {
                checkLane(lane);
                Unit unit = player.field[lane];
                if (unit == null || !unit.ready || unit.switched || !deployPhase) throw new IllegalArgumentException("Change a ready creature's stance before combat, once per round.");
                unit.stance = unit.stance == Stance.STRIKE ? Stance.GUARD : Stance.STRIKE;
                unit.switched = true;
                add(unit.card.getName() + " switches to " + unit.stance.name().toLowerCase(Locale.ROOT) + ".");
            }
            case END_TURN -> endRound();
            case CONCEDE -> {
                outcome = Outcome.DEFEAT;
                add("You conceded the duel.");
            }
        }
        revision++;
    }

    private void endRound() {
        add(rivalName + " takes its turn.");
        begin(rival);
        if (finishIfNeeded()) return;
        aiDeploy();
        for (int lane = 0; lane < LANES && outcome == Outcome.ACTIVE; lane++) {
            Unit unit = rival.field[lane];
            if (unit == null || !unit.ready) continue;
            if (unit.stance == Stance.GUARD && (player.field[lane] == null || unit.hp > unit.maxHp / 2)) {
                unit.stance = Stance.STRIKE;
                add(unit.card.getName() + " moves to Strike.");
            }
            if (unit.stance == Stance.STRIKE) strike(rival, player, lane);
            finishIfNeeded();
        }
        if (outcome != Outcome.ACTIVE) return;
        if (round >= MAX_ROUNDS) {
            outcome = player.core == rival.core ? Outcome.DRAW : player.core > rival.core ? Outcome.VICTORY : Outcome.DEFEAT;
            add("Round limit reached. The stronger remaining core decides the duel.");
            return;
        }
        round++;
        deployPhase = true;
        deployed = false;
        begin(player);
        finishIfNeeded();
        if (outcome == Outcome.ACTIVE) add("Round " + round + " — your turn.");
    }

    private void begin(Side side) {
        side.energy = Math.min(MAX_ENERGY, round + 2);
        for (Unit unit : side.field) if (unit != null) {
            unit.ready = true;
            unit.switched = false;
        }
        draw(side);
    }

    private void draw(Side side) {
        if (side.deck.isEmpty()) {
            side.fatigue += 350;
            damageCore(side, side.fatigue);
            add(side.label + " suffers " + side.fatigue + " exhaustion damage.");
        } else if (side.hand.size() < HAND_LIMIT) {
            side.hand.add(side.deck.removeFirst());
        }
    }

    private void deploy(Side side, int lane, int handIndex, Stance stance) {
        checkLane(lane);
        if (stance == null || side.field[lane] != null || handIndex < 0 || handIndex >= side.hand.size()) {
            throw new IllegalArgumentException("Choose a card from your hand and an empty lane.");
        }
        Card card = side.hand.get(handIndex);
        if (card.getRank() > side.energy) throw new IllegalArgumentException("Not enough energy to deploy this creature.");
        side.energy -= card.getRank();
        side.hand.remove(handIndex);
        Unit unit = new Unit(card, stance, side.lastDeployed);
        if (side.rallyElement != null && side.rallyElement.equals(card.getElementFamilyKey())) {
            unit.rally = side.rally;
            side.rally = 0;
            side.rallyElement = null;
            add(card.getName() + " receives a rally bonus of " + unit.rally + " ATK.");
        }
        side.lastDeployed = card;
        side.field[lane] = unit;
        add(side.label + " deploys " + card.getName() + " in lane " + (lane + 1) + " (" + stance.name().toLowerCase(Locale.ROOT) + ").");
    }

    private void aiDeploy() {
        int choice = -1;
        int target = -1;
        int best = Integer.MIN_VALUE;
        for (int lane = 0; lane < LANES; lane++) {
            if (rival.field[lane] != null) continue;
            for (int i = 0; i < rival.hand.size(); i++) {
                Card card = rival.hand.get(i);
                if (card.getRank() > rival.energy) continue;
                Unit foe = player.field[lane];
                int score = card.getAttack() / 5 + card.getDefense() / 7;
                if (foe == null) score += 250;
                else score += Math.max(0, card.getAttack() - foe.card.getDefense()) / 4;
                if (score > best) { best = score; choice = i; target = lane; }
            }
        }
        if (choice >= 0) {
            Card card = rival.hand.get(choice);
            Stance stance = player.field[target] != null && card.getDefense() > card.getAttack() + 200 ? Stance.GUARD : Stance.STRIKE;
            deploy(rival, target, choice, stance);
        }
    }

    private void strike(Side attacker, Side defender, int lane) {
        Unit source = attacker.field[lane];
        source.ready = false;
        Unit target = defender.field[lane];
        Stats sourceStats = stats(source, target, attacker);
        source.rally = 0;
        if (target == null) {
            int damage = Math.max(150, sourceStats.attack * 55 / 100);
            damageCore(defender, damage);
            add(source.card.getName() + " breaches lane " + (lane + 1) + " for " + damage + " core damage.");
            attacker.lastOutcome = 1;
            defender.lastOutcome = -1;
            return;
        }

        Stats targetStats = stats(target, source, defender);
        target.rally = 0;
        // Resolve both combatants' bonuses before applying damage, so effects cannot depend on update order.
        int damage = Math.max(100, sourceStats.attack - targetStats.defense / 3);
        target.hp = Math.max(0, target.hp - damage);
        add(source.card.getName() + " hits " + target.card.getName() + " for " + damage + ".");
        int counter = 0;
        if (target.hp > 0) {
            int counterPower = target.stance == Stance.GUARD ? targetStats.defense / 3 : targetStats.attack / 3;
            counter = Math.max(0, counterPower - sourceStats.defense / 5);
            source.hp = Math.max(0, source.hp - counter);
            if (counter > 0) add(target.card.getName() + " counters for " + counter + ".");
        }
        if (target.hp == 0) defeat(defender, lane);
        if (source.hp == 0) defeat(attacker, lane);
        int result = target.hp == 0 ? 1 : source.hp == 0 ? -1 : Integer.compare(damage, counter);
        attacker.lastOutcome = result;
        defender.lastOutcome = -result;
    }

    private void defeat(Side side, int lane) {
        Unit unit = side.field[lane];
        if (unit.card.getEffect() == Effect.RALLY) {
            side.rally = unit.card.getEffectStrength();
            side.rallyElement = unit.card.getElementFamilyKey();
        }
        side.field[lane] = null;
        side.discard++;
        add(unit.card.getName() + " falls. Lane " + (lane + 1) + " is open.");
    }

    private static Stats stats(Unit unit, Unit foe, Side side) {
        int atk = unit.card.getAttack() + unit.rally + (unit.stance == Stance.STRIKE ? 100 : -150);
        int def = unit.card.getDefense() + (unit.stance == Stance.GUARD ? 250 : -100);
        int power = unit.card.getEffectStrength();
        switch (unit.card.getEffect()) {
            case OVERHEAT -> { if (unit.stance == Stance.STRIKE) { atk += power; def -= 200; } }
            case PURSUIT -> { if (side.lastOutcome > 0) atk += power; }
            case VENGEANCE -> { if (side.lastOutcome < 0) atk += power; }
            case WARD -> { if (unit.stance == Stance.GUARD) def += power; }
            case ROOT -> { if (unit.sameElement) def += power; }
            case KINSHIP -> { if (unit.sameType) def += power; }
            case UNDERTOW -> { if (foe != null && foe.stance == Stance.STRIKE) def += power; }
            case FLOW -> {
                if (foe != null && foe.stance == Stance.STRIKE) def += power;
                if (foe != null && foe.stance == Stance.GUARD) atk += power;
            }
            default -> { }
        }
        if (foe != null) {
            if (foe.card.getEffect() == Effect.CURSE && unit.card.getRank() >= foe.card.getRank()) atk -= foe.card.getEffectStrength();
            if (foe.card.getEffect() == Effect.EXPOSE && unit.stance == Stance.GUARD) def -= foe.card.getEffectStrength();
        }
        return new Stats(Math.max(0, atk), Math.max(0, def));
    }

    private static void checkLane(int lane) {
        if (lane < 0 || lane >= LANES) throw new IllegalArgumentException("Choose a valid lane.");
    }

    private static void damageCore(Side side, int damage) { side.core = Math.max(0, side.core - damage); }

    private boolean finishIfNeeded() {
        if (player.core == 0 || rival.core == 0) {
            outcome = player.core == rival.core ? Outcome.DRAW : player.core == 0 ? Outcome.DEFEAT : Outcome.VICTORY;
            add(outcome == Outcome.VICTORY ? "Rival core destroyed. Victory!" : outcome == Outcome.DEFEAT ? "Your core has fallen." : "Both cores fell.");
        }
        return outcome != Outcome.ACTIVE;
    }

    private void add(String event) {
        log.addFirst(event);
        while (log.size() > 28) log.removeLast();
    }

    public synchronized View view() {
        List<LaneView> lanes = new ArrayList<>();
        for (int i = 0; i < LANES; i++) {
            lanes.add(new LaneView(i, unitView(player.field[i], rival.field[i], player), unitView(rival.field[i], player.field[i], rival)));
        }
        boolean canDeploy = deployPhase && !deployed && outcome == Outcome.ACTIVE
            && Arrays.stream(player.field).anyMatch(Objects::isNull)
            && player.hand.stream().anyMatch(card -> card.getRank() <= player.energy);
        return new View(matchId, revision, deckName, rivalName, round, player.core, rival.core, player.energy, player.deck.size(),
            rival.deck.size(), rival.hand.size(), player.discard, rival.discard, List.copyOf(player.hand), List.copyOf(lanes),
            canDeploy, deployPhase, outcome, List.copyOf(log));
    }

    private static UnitView unitView(Unit unit, Unit foe, Side side) {
        if (unit == null) return null;
        var values = stats(unit, foe, side);
        return new UnitView(unit.card, unit.hp, unit.maxHp, unit.stance, unit.ready, unit.switched, values.attack, values.defense);
    }

    private static final class Side {
        final String label;
        final Deque<Card> deck;
        final List<Card> hand = new ArrayList<>();
        final Unit[] field = new Unit[LANES];
        int core = CORE, energy, discard, fatigue, lastOutcome, rally;
        String rallyElement;
        Card lastDeployed;
        Side(String label, List<Card> cards, Random random) {
            this.label = label;
            var shuffled = new ArrayList<>(cards);
            Collections.shuffle(shuffled, random);
            deck = new ArrayDeque<>(shuffled);
        }
    }

    private static final class Unit {
        final Card card;
        final int maxHp;
        final boolean sameElement, sameType;
        int hp, rally;
        Stance stance;
        boolean ready, switched;
        Unit(Card card, Stance stance, Card previous) {
            this.card = card;
            this.stance = stance;
            this.maxHp = Math.max(900, card.getDefense() + 650);
            this.hp = maxHp;
            sameElement = previous != null && previous.getElementFamilyKey().equals(card.getElementFamilyKey());
            sameType = previous != null && previous.getCreatureType().equals(card.getCreatureType());
        }
    }

    private record Stats(int attack, int defense) {}
    public record UnitView(Card card, int hp, int maxHp, Stance stance, boolean ready, boolean switched, int attack, int defense) {}
    public record LaneView(int index, UnitView player, UnitView rival) {}
    public record View(String matchId, long revision, String deckName, String rivalName, int round, int playerCore, int rivalCore,
                       int energy, int playerDeck, int rivalDeck, int rivalHand, int playerDiscard, int rivalDiscard, List<Card> hand,
                       List<LaneView> lanes, boolean canDeploy, boolean deployPhase, Outcome outcome, List<String> log) {
        public boolean isActive() { return outcome == Outcome.ACTIVE; }
    }
}
