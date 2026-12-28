package ba.unze.battlecards.service;

import ba.unze.battlecards.config.ArenaRules;
import ba.unze.battlecards.model.ArenaDifficulty;
import ba.unze.battlecards.model.ArenaOutcome;
import ba.unze.battlecards.model.ArenaTactic;
import ba.unze.battlecards.model.Card;
import ba.unze.battlecards.model.MonsterDesign.Effect;

import java.time.Duration;
import java.time.Instant;
import java.util.*;

/** The server owns the deck order, legal actions, combat previews, outcomes and event stream. */
public final class ArenaMatch {
    public enum Stance { STRIKE, GUARD }
    public enum Action { DEPLOY, TACTIC, SWITCH, BATTLE, STRIKE, END_TURN, UNDO, CONCEDE }
    public enum Phase { DRAW, DEPLOYMENT, BATTLE, END, COMPLETE }
    public enum EventType { DRAW, ENERGY, DEPLOY, UNDO, MAGIC, TRAP_SET, TRAP_TRIGGER, HEAL, STANCE, ATTACK, EFFECT, BLOCK, DAMAGE, FALLEN, PHASE, RESULT }

    private final ArenaRules rules;
    private final ArenaDifficulty difficulty;
    private final Side player;
    private final Side rival;
    private final Random random;
    private final long deckId;
    private final String deckName;
    private final String rivalName;
    private final String matchId = UUID.randomUUID().toString();
    private final Instant startedAt = Instant.now();
    private final Deque<String> log = new ArrayDeque<>();
    private final List<BattleEvent> events = new ArrayList<>();
    private int round = 1;
    private long revision;
    private Phase phase = Phase.DRAW;
    private ArenaOutcome outcome = ArenaOutcome.ACTIVE;
    private String reason = "";
    private Instant endedAt;
    private int deployments, attacks;
    private static final int SUPPORT_SLOTS = 3;
    private final Deque<UndoState> undo = new ArrayDeque<>();

    public ArenaMatch(String deckName, List<Card> cards, String rivalName, List<Card> enemies, Random random) {
        this(0, deckName, cards, rivalName, enemies, ArenaDifficulty.NORMAL, ArenaRules.defaults(), random);
    }

    public ArenaMatch(long deckId, String deckName, List<Card> cards, String rivalName, List<Card> enemies,
                      ArenaDifficulty difficulty, ArenaRules rules, Random random) {
        if (cards.size() < Math.max(DeckService.MIN_CARDS, rules.startingHand())
            || enemies.size() < Math.max(DeckService.MIN_CARDS, rules.startingHand())
            || cards.size() > DeckService.MAX_CARDS || enemies.size() > DeckService.MAX_CARDS
            || cards.stream().anyMatch(Card::isRetired) || enemies.stream().anyMatch(Card::isRetired)) {
            throw new IllegalArgumentException("Both sides need a battle-ready deck.");
        }
        this.deckId = deckId;
        this.deckName = deckName;
        this.rivalName = rivalName;
        this.rules = rules;
        this.difficulty = Objects.requireNonNull(difficulty);
        this.random = Objects.requireNonNull(random);
        player = new Side("PLAYER", "You", cards);
        rival = new Side("RIVAL", rivalName, enemies);
        for (int i = 0; i < rules.startingHand(); i++) {
            player.hand.add(player.deck.removeFirst());
            rival.hand.add(rival.deck.removeFirst());
        }
        begin(player, true);
        message("Opening hands drawn. Deploy creatures before entering combat.");
    }

    public static int energyCost(Card card) {
        if (card.isSupport()) return card.getTactic().getCost();
        int level = card.getRank();
        return level <= 2 ? 1 : level <= 4 ? 2 : level == 5 ? 3 : level == 6 ? 4 : level == 7 ? 5 : 6;
    }

    public synchronized void act(String id, long expected, Action action, int lane, int handIndex, Stance stance) {
        act(id, expected, action, lane, -1, handIndex, stance);
    }

    public synchronized void act(String id, long expected, Action action, int lane, int target, int handIndex, Stance stance) {
        if (!matchId.equals(id) || revision != expected) throw new IllegalArgumentException("The arena has changed. Use the latest battle state.");
        if (outcome != ArenaOutcome.ACTIVE) throw new IllegalArgumentException("This battle has ended.");
        Objects.requireNonNull(action);
        // Validate before clearing the previous event stream or mutating the board.
        switch (action) {
            case DEPLOY -> {
                requireDeployment();
                validateDeploy(player, lane, handIndex, stance);
            }
            case TACTIC -> { requireDeployment(); validateTactic(player, lane, handIndex); }
            case UNDO -> { if (undo.isEmpty()) throw new IllegalArgumentException("No reversible placement this turn."); }
            case SWITCH -> {
                requireDeployment();
                validateSwitch(player, lane);
            }
            case BATTLE -> requireDeployment();
            case STRIKE -> validateAttack(player, rival, lane, target);
            case END_TURN, CONCEDE -> { }
        }
        events.clear();
        if (action == Action.DEPLOY || action == Action.SWITCH || (action == Action.TACTIC && staysOnField(player.hand.get(handIndex).getTactic()))) {
            undo.push(new UndoState());
        } else if (action != Action.UNDO && action != Action.BATTLE) undo.clear();
        switch (action) {
            case DEPLOY -> { deploy(player, lane, handIndex, stance); deployments++; }
            case TACTIC -> playTactic(player, lane, handIndex);
            case UNDO -> { undo.pop().restore(); phase = Phase.DEPLOYMENT; event(EventType.UNDO, player, -1, -1, null, 0, "Last placement undone."); }
            case SWITCH -> switchStance(player, lane);
            case BATTLE -> setPhase(Phase.BATTLE, player);
            case STRIKE -> {
                if (phase != Phase.BATTLE) setPhase(Phase.BATTLE, player);
                attacks++;
                strike(player, rival, lane, target);
                checkFinish("Core depleted");
            }
            case END_TURN -> endRound();
            case CONCEDE -> finish(ArenaOutcome.DEFEAT, "Surrendered");
        }
        revision++;
    }

    private void requireDeployment() {
        if (phase != Phase.DEPLOYMENT) throw new IllegalArgumentException("This action is only available during deployment.");
    }

    private void setPhase(Phase next, Side side) {
        phase = next;
        event(EventType.PHASE, side, -1, -1, null, 0, side.label + " · " + next.name().toLowerCase(Locale.ROOT) + " phase");
    }

    private void begin(Side side, boolean first) {
        setPhase(Phase.DRAW, side);
        side.turns++;
        side.capacity = Math.min(rules.maxEnergy(), rules.startingEnergy() + side.turns - 1);
        side.energy = side.capacity;
        for (Unit unit : side.field) if (unit != null) { unit.ready = true; unit.switched = false; }
        if (!first) draw(side);
        event(EventType.ENERGY, side, -1, -1, null, side.energy, side.label + " refreshes " + side.energy + " energy.");
        if (!checkFinish("Deck exhaustion")) setPhase(Phase.DEPLOYMENT, side);
    }

    private void draw(Side side) {
        if (side.hand.size() >= rules.handLimit()) {
            message(side.label + " keeps the next card in the deck (hand full).");
        } else if (side.deck.isEmpty()) {
            side.fatigue += 500;
            damage(side, side.fatigue, "Deck exhaustion");
        } else {
            side.hand.add(side.deck.removeFirst());
            event(EventType.DRAW, side, -1, -1, null, 1, side.label + " draws a card.");
        }
    }

    private void endRound() {
        setPhase(Phase.END, player);
        begin(rival, rival.turns == 0);
        if (outcome != ArenaOutcome.ACTIVE) return;
        rivalTactics();
        if (outcome != ArenaOutcome.ACTIVE) return;
        rivalDeploy();
        rivalTactics();
        if (outcome != ArenaOutcome.ACTIVE) return;
        rivalPrepareStances();
        setPhase(Phase.BATTLE, rival);
        rivalAttack();
        if (outcome != ArenaOutcome.ACTIVE) return;
        setPhase(Phase.END, rival);
        if (round >= rules.roundLimit()) {
            finish(player.hp == rival.hp ? ArenaOutcome.DRAW : player.hp > rival.hp ? ArenaOutcome.VICTORY : ArenaOutcome.DEFEAT, "Round limit");
            return;
        }
        round++;
        begin(player, false);
        if (outcome == ArenaOutcome.ACTIVE) message("Round " + round + " · your turn.");
    }

    private void validateDeploy(Side side, int lane, int index, Stance stance) {
        checkLane(lane);
        if (stance == null || side.field[lane] != null || index < 0 || index >= side.hand.size() || side.hand.get(index).isSupport()) {
            throw new IllegalArgumentException("Choose a card from your hand and an empty monster zone.");
        }
        if (energyCost(side.hand.get(index)) > side.energy) throw new IllegalArgumentException("Not enough energy to deploy this creature.");
    }

    private void deploy(Side side, int lane, int index, Stance stance) {
        validateDeploy(side, lane, index, stance);
        Card card = side.hand.remove(index);
        int cost = energyCost(card);
        side.energy -= cost;
        Unit unit = new Unit(card, stance, side.previous);
        if (side.rallyElement != null && side.rallyElement.equals(card.getElementFamilyKey())) {
            unit.rally = side.rally;
            side.rally = 0;
            side.rallyElement = null;
        }
        side.previous = card;
        side.field[lane] = unit;
        event(EventType.DEPLOY, side, lane, -1, card, cost, side.label + " deploys " + card.getName() + " for " + cost + " energy.");
        if (unit.rally > 0) event(EventType.EFFECT, side, lane, -1, card, unit.rally, card.getName() + " receives Rally +" + unit.rally + " ATK for its next clash.");
    }

    private void validateSwitch(Side side, int lane) {
        checkLane(lane);
        Unit unit = side.field[lane];
        if (unit == null || !unit.ready || unit.switched) throw new IllegalArgumentException("Only a ready creature may change position, once per turn.");
    }

    private void switchStance(Side side, int lane) {
        validateSwitch(side, lane);
        Unit unit = side.field[lane];
        unit.stance = unit.stance == Stance.STRIKE ? Stance.GUARD : Stance.STRIKE;
        unit.switched = true;
        event(EventType.STANCE, side, lane, -1, unit.card, 0, unit.card.getName() + " switches to " + unit.stance.name().toLowerCase(Locale.ROOT) + ".");
    }

    private void validateAttack(Side a, Side b, int lane, int target) {
        checkLane(lane);
        if (a == player && (phase != Phase.DEPLOYMENT && phase != Phase.BATTLE)) throw new IllegalArgumentException("Not your battle phase.");
        Unit unit = a.field[lane];
        if (unit == null || !unit.ready || unit.stance != Stance.STRIKE || (a == player && a.turns == 1)) {
            throw new IllegalArgumentException("Choose a ready creature in Strike position. The opening turn cannot attack.");
        }
        if (target == -1) {
            if (occupied(b) > 0) throw new IllegalArgumentException("Defeat the opposing monsters before attacking the core.");
        } else {
            checkLane(target);
            if (b.field[target] == null) throw new IllegalArgumentException("Choose an occupied opposing zone.");
        }
    }

    private static boolean staysOnField(ArenaTactic tactic) {
        return tactic.getKind() == ArenaTactic.Kind.TRAP || tactic == ArenaTactic.WAR_CHANT;
    }
    private int emptySupport(Side side) {
        for (int i = 0; i < SUPPORT_SLOTS; i++) if (side.support[i] == null) return i;
        return -1;
    }
    private int supportIndex(Side side, ArenaTactic tactic) {
        for (int i = 0; i < SUPPORT_SLOTS; i++)
            if (side.support[i] != null && side.support[i].getTactic() == tactic) return i;
        return -1;
    }
    private boolean canPlayTactic(Side side, Card card) {
        if (!card.isSupport() || side.energy < energyCost(card) || emptySupport(side) < 0) return false;
        ArenaTactic tactic = card.getTactic();
        if (staysOnField(tactic) && supportIndex(side, tactic) >= 0) return false;
        return switch (tactic) {
            case MENDING_SIGIL -> side.hp < rules.startingHp();
            case TIDAL_INSIGHT -> !side.deck.isEmpty() && side.hand.size() - 1 < rules.handLimit();
            default -> true;
        };
    }
    private void validateTactic(Side side, int lane, int index) {
        if (lane < 0 || lane >= SUPPORT_SLOTS || side.support[lane] != null || index < 0
            || index >= side.hand.size() || !canPlayTactic(side, side.hand.get(index))) {
            throw new IllegalArgumentException("Choose an affordable Magic or Trap card and an open support zone.");
        }
    }
    private void consumeSupport(Side side, int slot) {
        side.fallen.add(side.support[slot]);
        side.support[slot] = null;
    }
    private void playTactic(Side side, int lane, int index) {
        validateTactic(side, lane, index);
        Card card = side.hand.remove(index);
        ArenaTactic tactic = card.getTactic();
        side.energy -= tactic.getCost();
        side.support[lane] = card;
        if (tactic.getKind() == ArenaTactic.Kind.TRAP) {
            // Neither card name nor art index is exposed to the other player until activation.
            event(EventType.TRAP_SET, side, lane, -1, side == player ? card : null, tactic.getCost(), side.label + " sets a hidden trap.");
            return;
        }
        event(EventType.MAGIC, side, lane, -1, card, tactic.getCost(), side.label + " activates " + card.getName() + ".");
        switch (tactic) {
            case MENDING_SIGIL -> {
                int restored = Math.min(700, rules.startingHp() - side.hp);
                side.hp += restored;
                event(EventType.HEAL, side, -1, -1, card, restored, side.label + " restores " + restored + " HP.");
            }
            case TIDAL_INSIGHT -> {
                for (int i = 0; i < 2 && !side.deck.isEmpty() && side.hand.size() < rules.handLimit(); i++) draw(side);
            }
            case EMBER_PULSE -> damage(side == player ? rival : player, 450, card.getName());
            default -> {}
        }
        if (!staysOnField(tactic)) consumeSupport(side, lane);
        checkFinish("Core depleted");
    }

    private void rivalTactics() {
        for (int i = 0; i < rival.hand.size() && outcome == ArenaOutcome.ACTIVE; i++) {
            Card card = rival.hand.get(i);
            if (!card.isSupport()) continue;
            ArenaTactic tactic = card.getTactic();
            boolean useful = switch (tactic) {
                case WAR_CHANT -> round > 1 && Arrays.stream(rival.field).anyMatch(u -> u != null && u.ready && u.stance == Stance.STRIKE);
                case MENDING_SIGIL -> rival.hp <= rules.startingHp() - 500;
                case TIDAL_INSIGHT -> rival.hand.size() < rules.handLimit() && rival.deck.size() > 1;
                case EMBER_PULSE -> true;
                case AEGIS_SEAL, SNARE_RUNE, MIRROR_WARD, THORN_REBUKE -> occupied(player) > 0;
            };
            if (useful && canPlayTactic(rival, card) && (difficulty != ArenaDifficulty.EASY || random.nextBoolean())) {
                playTactic(rival, emptySupport(rival), i--);
            }
        }
    }

    private boolean hasTrap(Side side) {
        return Arrays.stream(side.support).anyMatch(c -> c != null && c.getTactic().getKind() == ArenaTactic.Kind.TRAP);
    }
    private ArenaTactic eligibleTrap(Side side, Unit foe, int projectedDamage) {
        for (Card c : side.support) {
            if (c == null) continue;
            ArenaTactic t = c.getTactic();
            if (t == ArenaTactic.SNARE_RUNE || t == ArenaTactic.THORN_REBUKE
                || t == ArenaTactic.AEGIS_SEAL && projectedDamage > 0
                || t == ArenaTactic.MIRROR_WARD && foe == null && projectedDamage > 0) return t;
        }
        return null;
    }

    /** Public previews include visible magic but never reveal an opponent's hidden trap. */
    private AttackPreview preview(Side a, Side b, int lane, int target) {
        return preview(a, b, lane, target, false);
    }

    private AttackPreview preview(Side a, Side b, int lane, int target, boolean resolveTrap) {
        Unit source = a.field[lane];
        Unit foe = target < 0 ? null : b.field[target];
        Stats attack = stats(source, foe, a);
        Stats defense = foe == null ? new Stats(0, 0, List.of()) : stats(foe, source, b);
        int comparison = foe == null ? 0 : foe.stance == Stance.STRIKE ? defense.attack : defense.defense;
        int effectiveAttack = attack.attack + (supportIndex(a, ArenaTactic.WAR_CHANT) >= 0 ? 350 : 0);
        int projected = foe == null ? effectiveAttack : foe.stance == Stance.STRIKE ? Math.max(0, effectiveAttack - comparison) : 0;
        ArenaTactic triggered = resolveTrap ? eligibleTrap(b, foe, projected) : null;
        if (triggered == ArenaTactic.SNARE_RUNE) effectiveAttack = Math.max(0, effectiveAttack - 400);
        int diff = effectiveAttack - comparison;
        boolean sourceFalls = foe != null && foe.stance == Stance.STRIKE && diff <= 0;
        boolean targetFalls = foe != null && (diff > 0 || (diff == 0 && foe.stance == Stance.STRIKE));
        int toDefender = foe == null ? effectiveAttack : foe.stance == Stance.STRIKE ? Math.max(0, diff) : 0;
        int toAttacker = foe != null && foe.stance == Stance.STRIKE ? Math.max(0, -diff) : 0;
        String result = foe == null ? "Direct strike" : targetFalls && sourceFalls ? "Both creatures fall"
            : targetFalls ? "Target defeated" : sourceFalls ? "Attacker defeated" : "Blocked";
        if (triggered == ArenaTactic.AEGIS_SEAL) toDefender = Math.max(0, toDefender - 600);
        if (triggered == ArenaTactic.MIRROR_WARD) toDefender = Math.max(0, toDefender - 950);
        if (triggered == ArenaTactic.THORN_REBUKE) toAttacker += 350;
        List<String> mods = new ArrayList<>(attack.modifiers);
        mods.addAll(defense.modifiers);
        if (supportIndex(a, ArenaTactic.WAR_CHANT) >= 0) mods.add("War Chant: +350 ATK");
        if (!resolveTrap && hasTrap(b)) mods.add("A hidden trap may alter this result.");
        if (triggered != null) mods.add(triggered.getLabel() + " triggers.");
        return new AttackPreview(lane, target, source.card.getName(), foe == null ? "Rival core" : foe.card.getName(),
            effectiveAttack, comparison, foe == null ? "HP" : foe.stance == Stance.STRIKE ? "ATK" : "DEF",
            sourceFalls, targetFalls, Math.min(b.hp, toDefender), Math.min(a.hp, toAttacker), result, List.copyOf(mods), triggered);
    }

    private void strike(Side a, Side b, int lane, int target) {
        validateAttack(a, b, lane, target);
        Unit unit = a.field[lane];
        Unit foe = target < 0 ? null : b.field[target];
        AttackPreview plan = preview(a, b, lane, target, true);
        unit.ready = false;
        event(EventType.ATTACK, a, lane, target, unit.card, plan.attack(), unit.card.getName() + " attacks " + (foe == null ? b.label + "'s core" : foe.card.getName()) + ".");
        if (supportIndex(a, ArenaTactic.WAR_CHANT) >= 0) {
            int slot = supportIndex(a, ArenaTactic.WAR_CHANT);
            Card magic = a.support[slot];
            consumeSupport(a, slot);
            event(EventType.MAGIC, a, slot, target, magic, 350, "War Chant empowers the attack.");
        }
        if (plan.triggeredTrap() != null) {
            int slot = supportIndex(b, plan.triggeredTrap());
            Card trap = b.support[slot];
            consumeSupport(b, slot);
            event(EventType.TRAP_TRIGGER, b, slot, lane, trap, 0, b.label + " reveals " + trap.getName() + ".");
        }
        for (String mod : stats(unit, foe, a).modifiers) event(EventType.EFFECT, a, lane, target, unit.card, 0, mod);
        if (foe != null) for (String mod : stats(foe, unit, b).modifiers) event(EventType.EFFECT, b, target, lane, foe.card, 0, mod);
        unit.rally = 0; unit.synergyAvailable = false;
        if (foe != null) { foe.rally = 0; foe.synergyAvailable = false; }
        if (plan.damageToDefender() > 0) damage(b, plan.damageToDefender(), unit.card.getName());
        if (plan.damageToAttacker() > 0) damage(a, plan.damageToAttacker(), foe == null ? "Thorn Rebuke" : foe.card.getName());
        if (plan.targetFalls()) fall(b, target);
        if (plan.sourceFalls()) fall(a, lane);
        if (foe != null && !plan.targetFalls() && !plan.sourceFalls()) {
            event(EventType.BLOCK, b, target, lane, foe.card, 0, foe.card.getName() + " blocks the attack.");
        }
        int result = foe == null ? (plan.damageToDefender() > 0 ? 1 : 0) : plan.targetFalls() == plan.sourceFalls() ? 0 : plan.targetFalls() ? 1 : -1;
        a.lastOutcome = result;
        b.lastOutcome = -result;
    }

    private void fall(Side side, int lane) {
        Unit unit = side.field[lane];
        if (unit.card.getEffect() == Effect.RALLY) {
            side.rally = unit.card.getEffectStrength();
            side.rallyElement = unit.card.getElementFamilyKey();
            event(EventType.EFFECT, side, lane, -1, unit.card, side.rally, unit.card.getName() + " leaves a Rally bonus for the next matching ally.");
        }
        side.field[lane] = null;
        side.fallen.add(unit.card);
        event(EventType.FALLEN, side, lane, -1, unit.card, 0, unit.card.getName() + " falls.");
    }

    private static Stats stats(Unit unit, Unit foe, Side side) {
        Card card = unit.card;
        int attack = card.getAttack() + (unit.stance == Stance.STRIKE ? 100 : -150);
        int defense = card.getDefense() + (unit.stance == Stance.GUARD ? 250 : -100);
        List<String> modifiers = new ArrayList<>();
        int power = card.getEffectStrength(), atk = 0, def = 0;
        if (unit.rally > 0) { attack += unit.rally; modifiers.add(card.getName() + " · Rally +" + unit.rally + " ATK"); }
        switch (card.getEffect()) {
            case OVERHEAT -> { if (unit.stance == Stance.STRIKE) { atk = power; def = -200; } }
            case PURSUIT -> { if (side.lastOutcome > 0) atk = power; }
            case VENGEANCE -> { if (side.lastOutcome < 0) atk = power; }
            case WARD -> { if (unit.stance == Stance.GUARD) def = power; }
            case ROOT -> { if (unit.synergyAvailable && unit.sameElement) def = power; }
            case KINSHIP -> { if (unit.synergyAvailable && unit.sameType) def = power; }
            case UNDERTOW -> { if (foe != null && foe.stance == Stance.STRIKE) def = power; }
            case FLOW -> {
                if (foe != null && foe.stance == Stance.STRIKE) def = power;
                if (foe != null && foe.stance == Stance.GUARD) atk = power;
            }
            default -> { }
        }
        if (atk != 0 || def != 0) modifiers.add(card.getName() + " · " + card.getEffect().name() + " " + change(atk, def));
        attack += atk;
        defense += def;
        if (foe != null) {
            if (foe.card.getEffect() == Effect.CURSE && card.getRank() >= foe.card.getRank()) {
                attack -= foe.card.getEffectStrength();
                modifiers.add(foe.card.getName() + " · Curse -" + foe.card.getEffectStrength() + " ATK to " + card.getName());
            }
            if (foe.card.getEffect() == Effect.EXPOSE && unit.stance == Stance.GUARD) {
                defense -= foe.card.getEffectStrength();
                modifiers.add(foe.card.getName() + " · Expose -" + foe.card.getEffectStrength() + " DEF to " + card.getName());
            }
        }
        return new Stats(Math.max(0, attack), Math.max(0, defense), List.copyOf(modifiers));
    }

    private static String change(int atk, int def) {
        return (atk == 0 ? "" : String.format("%+d ATK", atk)) + (atk != 0 && def != 0 ? " / " : "")
            + (def == 0 ? "" : String.format("%+d DEF", def));
    }

    // AI only evaluates its own hand and the visible fields. It never inspects the player's hand or either future draw.
    private void rivalDeploy() {
        while (emptyZone(rival) >= 0) {
            var choices = deploymentChoices(rival.energy, -1);
            if (choices.isEmpty()) return;
            Deployment chosen;
            if (difficulty == ArenaDifficulty.EASY) {
                if (random.nextInt(6) == 0) return;
                chosen = choices.get(random.nextInt(choices.size()));
            } else {
                var ranked = choices.stream().sorted(Comparator.comparingDouble(this::deploymentScore).reversed()).toList();
                // Normal plays plausible alternatives instead of always taking the optimal visible move.
                chosen = difficulty == ArenaDifficulty.NORMAL && ranked.size() > 1 && random.nextInt(3) == 0
                    ? ranked.get(1) : ranked.getFirst();
            }
            deploy(rival, emptyZone(rival), chosen.handIndex, chosen.stance);
        }
    }

    private List<Deployment> deploymentChoices(int energy, int exclude) {
        List<Deployment> choices = new ArrayList<>();
        for (int i = 0; i < rival.hand.size(); i++) {
            Card card = rival.hand.get(i);
            if (i == exclude || card.isSupport() || energyCost(card) > energy) continue;
            for (Stance stance : Stance.values()) choices.add(new Deployment(i, stance));
        }
        return choices;
    }

    private double deploymentScore(Deployment option) {
        Card card = rival.hand.get(option.handIndex);
        double score = singleDeploymentScore(card, option.stance);
        if (difficulty == ArenaDifficulty.EXPERT && occupied(rival) + 1 < rules.lanes()) {
            int remaining = rival.energy - energyCost(card);
            double next = deploymentChoices(remaining, option.handIndex).stream()
                .mapToDouble(candidate -> singleDeploymentScore(rival.hand.get(candidate.handIndex), candidate.stance))
                .max().orElse(0);
            score += Math.max(0, next) * .72;
        }
        return score;
    }

    private double singleDeploymentScore(Card card, Stance stance) {
        int strongest = Arrays.stream(player.field).filter(Objects::nonNull).mapToInt(unit -> stats(unit, null, player).attack).max().orElse(0);
        double score = (stance == Stance.STRIKE ? card.getAttack() * .85 + card.getDefense() * .15
            : card.getDefense() * .9 + card.getAttack() * .1) - energyCost(card) * 100;
        if (stance == Stance.GUARD && strongest > card.getAttack() + 100) score += 350;
        if (stance == Stance.STRIKE && occupied(player) == 0) score += 160;
        if (difficulty.ordinal() >= ArenaDifficulty.HARD.ordinal()) {
            Unit candidate = new Unit(card, stance, rival.previous);
            score += (stats(candidate, null, rival).attack - card.getAttack() + stats(candidate, null, rival).defense - card.getDefense()) * .55;
            if (card.getEffect() == Effect.RALLY) score += 100;
            if (rival.rallyElement != null && rival.rallyElement.equals(card.getElementFamilyKey())) score += rival.rally * .6;
        }
        return score;
    }

    private void rivalPrepareStances() {
        for (int lane = 0; lane < rules.lanes(); lane++) {
            Unit unit = rival.field[lane];
            if (unit == null || !unit.ready || unit.switched) continue;
            if (difficulty == ArenaDifficulty.EASY) {
                if (unit.stance == Stance.GUARD && random.nextBoolean()) switchStance(rival, lane);
                continue;
            }
            Stance original = unit.stance;
            unit.stance = Stance.STRIKE;
            int source = lane;
            double best = possibleTargets(player).stream().mapToDouble(target -> attackScore(preview(rival, player, source, target))).max().orElse(-1000);
            unit.stance = original;
            if (original == Stance.GUARD && best > 0) switchStance(rival, lane);
            else if (original == Stance.STRIKE && best < -150 && difficulty.ordinal() >= ArenaDifficulty.HARD.ordinal()) switchStance(rival, lane);
        }
    }

    private void rivalAttack() {
        while (outcome == ArenaOutcome.ACTIVE) {
            List<AttackPreview> options = attackOptions(rival, player);
            if (options.isEmpty()) return;
            AttackPreview chosen;
            if (difficulty == ArenaDifficulty.EASY) {
                if (random.nextInt(5) == 0) return;
                chosen = options.get(random.nextInt(options.size()));
            } else {
                var ranked = options.stream().filter(option -> attackScore(option) > 0)
                    .sorted(Comparator.comparingDouble(this::attackScore).reversed()).toList();
                if (ranked.isEmpty()) return;
                chosen = difficulty == ArenaDifficulty.NORMAL && ranked.size() > 1 && random.nextInt(3) == 0
                    && attackScore(ranked.getFirst()) < 100_000 ? ranked.get(1) : ranked.getFirst();
            }
            strike(rival, player, chosen.lane(), chosen.target());
            checkFinish("Core depleted");
        }
    }

    private double attackScore(AttackPreview option) {
        if (option.damageToDefender() >= player.hp) return 100_000;
        if (option.damageToAttacker() >= rival.hp) return -100_000;
        double score = option.damageToDefender() * 1.0 - option.damageToAttacker() * 1.15;
        if (option.targetFalls()) {
            Unit enemy = player.field[option.target()];
            score += 500 + enemy.card.getRank() * 90;
        }
        if (option.sourceFalls()) {
            Unit own = rival.field[option.lane()];
            score -= 600 + own.card.getRank() * 110;
        }
        if (difficulty.ordinal() >= ArenaDifficulty.HARD.ordinal()) {
            if (option.targetFalls() && player.field[option.target()].card.getEffect() == Effect.RALLY) score -= 160;
            if (option.sourceFalls() && rival.field[option.lane()].card.getEffect() == Effect.RALLY) score += 170;
        }
        // Bounded one-step lookahead: clearing the final enemy opens the core to other ready attackers.
        if (difficulty == ArenaDifficulty.EXPERT && option.targetFalls() && occupied(player) == 1) {
            for (int lane = 0; lane < rules.lanes(); lane++) {
                Unit ally = rival.field[lane];
                if (lane != option.lane() && ally != null && ally.ready && ally.stance == Stance.STRIKE) score += stats(ally, null, rival).attack * .65;
            }
        }
        return score;
    }

    private List<AttackPreview> attackOptions(Side a, Side b) {
        List<AttackPreview> options = new ArrayList<>();
        if (outcome != ArenaOutcome.ACTIVE || (a == player && a.turns == 1)) return options;
        for (int lane = 0; lane < rules.lanes(); lane++) {
            Unit unit = a.field[lane];
            if (unit != null && unit.ready && unit.stance == Stance.STRIKE) {
                for (int target : possibleTargets(b)) options.add(preview(a, b, lane, target));
            }
        }
        return options;
    }

    private List<Integer> possibleTargets(Side side) {
        List<Integer> targets = new ArrayList<>();
        for (int i = 0; i < rules.lanes(); i++) if (side.field[i] != null) targets.add(i);
        return targets.isEmpty() ? List.of(-1) : targets;
    }

    private int emptyZone(Side side) {
        for (int i = 0; i < rules.lanes(); i++) if (side.field[i] == null) return i;
        return -1;
    }

    private static int occupied(Side side) { return (int) Arrays.stream(side.field).filter(Objects::nonNull).count(); }
    private void checkLane(int lane) { if (lane < 0 || lane >= rules.lanes()) throw new IllegalArgumentException("Choose a valid monster zone."); }

    private void damage(Side side, int amount, String source) {
        int actual = Math.min(side.hp, Math.max(0, amount));
        side.hp -= actual;
        event(EventType.DAMAGE, side, -1, -1, null, actual, source + " deals " + actual + " HP damage to " + side.label + ".");
    }

    private boolean checkFinish(String why) {
        if (player.hp == 0 || rival.hp == 0) finish(player.hp == rival.hp ? ArenaOutcome.DRAW : player.hp == 0 ? ArenaOutcome.DEFEAT : ArenaOutcome.VICTORY, why);
        return outcome != ArenaOutcome.ACTIVE;
    }

    private void finish(ArenaOutcome result, String why) {
        if (outcome != ArenaOutcome.ACTIVE) return;
        outcome = result;
        reason = why;
        endedAt = Instant.now();
        phase = Phase.COMPLETE;
        event(EventType.RESULT, player, -1, -1, null, 0, outcome.name() + " · " + why);
    }

    private void message(String text) {
        log.addFirst(text);
        while (log.size() > 48) log.removeLast();
    }

    private void event(EventType type, Side side, int lane, int target, Card card, int amount, String text) {
        message(text);
        events.add(new BattleEvent(type.name(), side.key, lane, target, card == null ? "" : card.getName(),
            card == null ? "" : card.getElementFamilyKey(), card == null ? "" : card.getCreatureType(),
            card == null ? -1 : card.getArtIndex(), amount, text,
            ArenaCueTier.forCard(card, type == EventType.ATTACK ? amount : 0)));
    }

    public synchronized Completion completion() {
        if (outcome == ArenaOutcome.ACTIVE) return null;
        return new Completion(UUID.fromString(matchId), deckId, deckName, rivalName, difficulty, outcome,
            rules.startingHp(), player.hp, rival.hp, round, Math.max(0, Duration.between(startedAt, endedAt).toSeconds()),
            deployments, attacks, endedAt, reason);
    }

    public synchronized View view() {
        List<LaneView> lanes = new ArrayList<>();
        for (int i = 0; i < rules.lanes(); i++) lanes.add(new LaneView(i, unitView(player.field[i], player), unitView(rival.field[i], rival)));
        boolean canDeploy = phase == Phase.DEPLOYMENT && emptyZone(player) >= 0
            && player.hand.stream().anyMatch(card -> !card.isSupport() && energyCost(card) <= player.energy);
        List<AttackPreview> previews = (phase == Phase.DEPLOYMENT || phase == Phase.BATTLE) ? attackOptions(player, rival) : List.of();
        return new View(matchId, revision, deckName, rivalName, difficulty, phase, round, rules.startingHp(),
            player.hp, rival.hp, player.energy, player.capacity, rival.energy, rival.capacity, rules.maxEnergy(),
            player.deck.size(), rival.deck.size(), rival.hand.size(), player.fallen.size(), rival.fallen.size(),
            List.copyOf(player.hand), player.hand.stream().map(ArenaMatch::energyCost).toList(), List.copyOf(lanes),
            canDeploy, outcome, reason, List.copyOf(log), List.copyOf(events), List.copyOf(previews), deployments, attacks,
            java.util.stream.IntStream.range(0, player.hand.size()).filter(i -> player.hand.get(i).isSupport())
                .mapToObj(i -> new TacticView(i, player.hand.get(i), phase == Phase.DEPLOYMENT && canPlayTactic(player, player.hand.get(i)))).toList(),
            supportView(player, false), supportView(rival, true), outcome == ArenaOutcome.ACTIVE && !undo.isEmpty());
    }

    private List<SupportView> supportView(Side side, boolean hideTraps) {
        List<SupportView> slots = new ArrayList<>();
        for (int i = 0; i < SUPPORT_SLOTS; i++) {
            Card card = side.support[i];
            boolean hidden = hideTraps && card != null && card.getTactic().getKind() == ArenaTactic.Kind.TRAP;
            slots.add(new SupportView(i, hidden ? null : card, hidden));
        }
        return List.copyOf(slots);
    }

    // Only reversible placements are snapshotted; draws, damage and resolved attacks cannot be rewound.
    private final class UndoState {
        final List<Card> hand = List.copyOf(player.hand);
        final Unit[] field = Arrays.stream(player.field).map(u -> u == null ? null : new Unit(u)).toArray(Unit[]::new);
        final Card[] support = player.support.clone();
        final int energy = player.energy, deployed = deployments, rally = player.rally;
        final String rallyElement = player.rallyElement;
        final Card previous = player.previous;
        final List<String> messages = List.copyOf(log);
        void restore() {
            player.hand.clear(); player.hand.addAll(hand);
            System.arraycopy(field, 0, player.field, 0, field.length);
            System.arraycopy(support, 0, player.support, 0, support.length);
            player.energy = energy; deployments = deployed; player.rally = rally;
            player.rallyElement = rallyElement; player.previous = previous;
            log.clear(); log.addAll(messages);
        }
    }

    private static UnitView unitView(Unit unit, Side side) {
        if (unit == null) return null;
        Stats values = stats(unit, null, side);
        return new UnitView(unit.card, unit.stance, unit.ready, unit.switched, values.attack, values.defense, values.modifiers);
    }

    private final class Side {
        final String key, label;
        final Deque<Card> deck;
        final List<Card> hand = new ArrayList<>();
        final List<Card> fallen = new ArrayList<>();
        final Unit[] field = new Unit[rules.lanes()];
        int hp = rules.startingHp(), turns, capacity, energy, fatigue, lastOutcome, rally;
        String rallyElement;
        Card previous;
        final Card[] support = new Card[SUPPORT_SLOTS];
        Side(String key, String label, List<Card> cards) {
            this.key = key; this.label = label;
            var shuffled = new ArrayList<>(cards);
            Collections.shuffle(shuffled, random);
            deck = new ArrayDeque<>(shuffled);
        }
    }

    private static final class Unit {
        final Card card;
        final boolean sameElement, sameType;
        Stance stance;
        boolean ready, switched, synergyAvailable = true;
        int rally;
        Unit(Unit source) {
            card = source.card; sameElement = source.sameElement; sameType = source.sameType; stance = source.stance;
            ready = source.ready; switched = source.switched; synergyAvailable = source.synergyAvailable; rally = source.rally;
        }
        Unit(Card card, Stance stance, Card previous) {
            this.card = card; this.stance = stance;
            sameElement = previous != null && previous.getElementFamilyKey().equals(card.getElementFamilyKey());
            sameType = previous != null && previous.getCreatureType().equals(card.getCreatureType());
        }
    }

    private record Stats(int attack, int defense, List<String> modifiers) {}
    private record Deployment(int handIndex, Stance stance) {}
    public record UnitView(Card card, Stance stance, boolean ready, boolean switched, int attack, int defense, List<String> modifiers) {}
    public record LaneView(int index, UnitView player, UnitView rival) {}
    public record AttackPreview(int lane, int target, String attacker, String defender, int attack, int opposing, String opposingStat,
                                boolean sourceFalls, boolean targetFalls, int damageToDefender, int damageToAttacker, String result, List<String> modifiers, ArenaTactic triggeredTrap) {}
    public record TacticView(int index, Card card, boolean playable) {}
    public record SupportView(int index, Card card, boolean hidden) {
        public boolean isEmpty() { return card == null && !hidden; }
    }
    public record BattleEvent(String type, String side, int lane, int target, String cardName, String element, String creature,
                              int artIndex, int amount, String message, ArenaCueTier audioTier) {}
    public record Completion(UUID matchId, long deckId, String deckName, String rivalName, ArenaDifficulty difficulty, ArenaOutcome outcome,
                             int startingHp, int playerHp, int rivalHp, int rounds, long durationSeconds, int deployments, int attacks,
                             Instant completedAt, String reason) {}
    public record View(String matchId, long revision, String deckName, String rivalName, ArenaDifficulty difficulty, Phase phase, int round,
                       int coreMax, int playerCore, int rivalCore, int energy, int energyCapacity, int rivalEnergy, int rivalCapacity, int maxEnergy,
                       int playerDeck, int rivalDeck, int rivalHand, int playerDiscard, int rivalDiscard, List<Card> hand, List<Integer> costs,
                       List<LaneView> lanes, boolean canDeploy, ArenaOutcome outcome, String reason, List<String> log, List<BattleEvent> events,
                       List<AttackPreview> previews, int deployments, int attacks, List<TacticView> tactics,
                       List<SupportView> playerSupport, List<SupportView> rivalSupport, boolean canUndo) {
        public boolean isActive() { return outcome == ArenaOutcome.ACTIVE; }
        public boolean isDeployPhase() { return phase == Phase.DEPLOYMENT; }
        public boolean isRivalFieldEmpty() { return lanes.stream().noneMatch(lane -> lane.rival() != null); }
    }
}
