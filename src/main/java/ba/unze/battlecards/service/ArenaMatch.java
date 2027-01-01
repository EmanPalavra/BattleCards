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
    public enum Action { DEPLOY, TACTIC, ACTIVATE, SWITCH, RETREAT, REDRAW, CYCLE, TRAP_MODE, BATTLE, STRIKE, END_TURN, UNDO, CONCEDE }
    public enum Phase { DRAW, DEPLOYMENT, BATTLE, END, COMPLETE }
    public enum EventType { DRAW, REDRAW, CYCLE, ENERGY, DEPLOY, RETREAT, RECALL, UNDO, MAGIC, TRAP_SET, TRAP_MODE, TRAP_TRIGGER, SUPPORT_BREAK, HEAL, STANCE, ATTACK, EFFECT, BLOCK, DAMAGE, FALLEN, PHASE, RESULT }

    private final ArenaRules rules;
    private final ArenaDifficulty difficulty;
    private final boolean fullFormat;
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
        this.fullFormat = cards.size() >= DeckService.STANDARD_MIN_CARDS && enemies.size() >= DeckService.STANDARD_MIN_CARDS;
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
        return card.getArenaEnergyCost();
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
                validateDeploy(player, lane, handIndex, stance, target);
            }
            case TACTIC -> { requireDeployment(); validateTactic(player, lane, handIndex, target); }
            case ACTIVATE -> { requireDeployment(); validateAbility(player, lane, target); }
            case REDRAW -> { if (!canRedraw()) throw new IllegalArgumentException("Redraw is available only before your first action."); }
            case CYCLE -> { requireDeployment(); validateCycle(player, handIndex); }
            case TRAP_MODE -> { requireDeployment(); validateTrapMode(player, lane); }
            case UNDO -> { if (undo.isEmpty()) throw new IllegalArgumentException("No reversible placement this turn."); }
            case SWITCH -> {
                requireDeployment();
                validateSwitch(player, lane);
            }
            case RETREAT -> { requireDeployment(); validateRetreat(player, lane); }
            case BATTLE -> requireDeployment();
            case STRIKE -> validateAttack(player, rival, lane, target);
            case END_TURN, CONCEDE -> { }
        }
        events.clear();
        if (action == Action.DEPLOY || action == Action.SWITCH || action == Action.RETREAT || action == Action.TRAP_MODE || (action == Action.TACTIC && staysOnField(player.hand.get(handIndex).getTactic()))) {
            undo.push(new UndoState());
        } else if (action != Action.UNDO && action != Action.BATTLE) undo.clear();
        switch (action) {
            case DEPLOY -> { deploy(player, lane, handIndex, stance, target); deployments++; }
            case TACTIC -> playTactic(player, lane, handIndex, target);
            case ACTIVATE -> activateAbility(player, lane, target);
            case REDRAW -> redraw(player);
            case CYCLE -> cycle(player, handIndex);
            case TRAP_MODE -> toggleTrap(player, lane);
            case UNDO -> { undo.pop().restore(); phase = Phase.DEPLOYMENT; event(EventType.UNDO, player, -1, -1, null, 0, "Last placement undone."); }
            case SWITCH -> switchStance(player, lane);
            case RETREAT -> retreat(player, lane);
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
        side.capacity = rules.tacticalDuel() ? 0 : Math.min(rules.maxEnergy(), rules.startingEnergy() + side.turns - 1);
        side.energy = side.capacity;
        side.normalUsed = false;
        side.specialUsed = false;
        side.specialElement = "";
        side.magicUsed.clear();
        side.activatedEffects.clear();
        side.wellspringUsed = false;
        side.lockdownUsed = false;
        side.channelUsed = false;
        side.insightUsed = false;
        side.refundUsed = false;
        side.recallUsed = false;
        side.retreatUsed = false;
        side.cycleUsed = false;
        side.breachUsed = false;
        for (Unit unit : side.field) if (unit != null) { unit.ready = true; unit.switched = false; }
        if (!first) draw(side);
        if (!rules.tacticalDuel()) event(EventType.ENERGY, side, -1, -1, null, side.energy, side.label + " refreshes " + side.energy + " energy.");
        if (!checkFinish("Deck exhaustion")) setPhase(Phase.DEPLOYMENT, side);
    }

    private void draw(Side side) {
        if (rules.tacticalDuel() && side.deck.isEmpty()) {
            finish(side == player ? ArenaOutcome.DEFEAT : ArenaOutcome.VICTORY, "Deck exhausted");
        } else if (side.hand.size() >= rules.handLimit()) {
            message(side.label + " keeps the next card in the deck (hand full).");
        } else if (side.deck.isEmpty()) {
            side.fatigue += 500;
            damage(side, side.fatigue, "Deck exhaustion");
        } else {
            side.hand.add(side.deck.removeFirst());
            event(EventType.DRAW, side, -1, -1, null, 1, side.label + " draws a card.");
        }
    }

    private boolean canRedraw() {
        return phase == Phase.DEPLOYMENT && round == 1 && revision == 0;
    }

    private void redraw(Side side) {
        var cards = new ArrayList<>(side.deck);
        cards.addAll(side.hand);
        Collections.shuffle(cards, random);
        side.deck.clear();
        side.deck.addAll(cards);
        side.hand.clear();
        for (int i = 0; i < rules.startingHand(); i++) side.hand.add(side.deck.removeFirst());
        event(EventType.REDRAW, side, -1, -1, null, rules.startingHand(), side.label + " replaces the opening hand.");
    }

    private boolean canCycle(Side side) {
        return phase == Phase.DEPLOYMENT && !side.cycleUsed && !side.deck.isEmpty()
            && !side.hand.isEmpty() && (rules.tacticalDuel() ? side.hp > 500 : side.energy >= 1);
    }

    private void validateCycle(Side side, int index) {
        if (!canCycle(side) || index < 0 || index >= side.hand.size())
            throw new IllegalArgumentException("Exchange requires a card in hand, a remaining draw and sufficient resources; once per turn.");
    }

    private void cycle(Side side, int index) {
        validateCycle(side, index);
        Card card = side.hand.remove(index);
        side.fallen.add(card);
        if (rules.tacticalDuel()) damage(side, 500, "Exchange cost"); else side.energy--;
        side.cycleUsed = true;
        event(EventType.CYCLE, side, -1, -1, card, 1, side.label + " exchanges " + card.getName() + " for a new card.");
        draw(side);
    }

    private void rivalCycle() {
        if (rules.tacticalDuel() && rival.normalUsed || !canCycle(rival) || emptyZone(rival) < 0 || !deploymentChoices(rival.energy, -1).isEmpty()) return;
        int index = -1;
        for (int i = 0; i < rival.hand.size(); i++) {
            Card card = rival.hand.get(i);
            if (index < 0 || energyCost(card) > energyCost(rival.hand.get(index))) index = i;
        }
        if (index >= 0 && (rules.tacticalDuel() ? rival.hand.size() >= 4 : rival.energy >= 2 || rival.hand.size() == rules.handLimit())) {
            cycle(rival, index);
            rivalDeploy();
            rivalTactics();
        }
    }

    private void endRound() {
        setPhase(Phase.END, player);
        // Full decks compensate the second side for missing first placement and first attack.
        begin(rival, !rules.tacticalDuel() && !fullFormat && rival.turns == 0);
        if (outcome != ArenaOutcome.ACTIVE) return;
        rivalTactics();
        if (outcome != ArenaOutcome.ACTIVE) return;
        rivalUpgrade();
        rivalDeploy();
        if (outcome != ArenaOutcome.ACTIVE) return;
        rivalTactics();
        if (outcome != ArenaOutcome.ACTIVE) return;
        rivalCycle();
        if (outcome != ArenaOutcome.ACTIVE) return;
        rivalActivateEffects();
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

    private List<AbilityTarget> abilityTargets(Side side, int lane) {
        Unit unit = side.field[lane];
        if (!rules.tacticalDuel() || unit == null || !unit.ready) return List.of();
        Effect effect = activeEffect(unit);
        if (!effect.isActivated() || side.activatedEffects.contains(effect) || side.hp <= effect.getActivationCost()) return List.of();
        int power = unit.card.getEffectStrength();
        Side opponent = other(side);
        List<AbilityTarget> targets = new ArrayList<>();
        switch (effect) {
            case FOCUS -> {
                if (!side.channelUsed && !side.deck.isEmpty() && side.hand.size() < rules.handLimit()
                        && matchingAlly(unit, side, false, false)) targets.add(new AbilityTarget(-1, "Draw a card"));
            }
            case SCOUR -> {
                if (matchingAlly(unit, side, false, false)) {
                    for (int i = 0; i < SUPPORT_SLOTS; i++) if (opponent.support[i] != null) {
                        Card card = opponent.support[i];
                        String label = card.getTactic().getKind() == ArenaTactic.Kind.TRAP ? "Set card" : card.getName();
                        targets.add(new AbilityTarget(i, "Opponent support " + (i + 1) + " · " + label));
                    }
                }
            }
            case FORTIFY, PIN, HEX -> {
                Unit[] field = effect == Effect.FORTIFY ? side.field : opponent.field;
                for (int i = 0; i < field.length; i++) {
                    Unit candidate = field[i];
                    if (candidate == null || candidate == unit) continue;
                    boolean legal = switch (effect) {
                        case FORTIFY -> candidate.stance == Stance.GUARD && candidate.fortify < power;
                        case PIN -> candidate.stance == Stance.STRIKE && candidate.card.getRank() <= power;
                        case HEX -> activeEffect(candidate) != Effect.NONE && candidate.card.getRank() <= power;
                        default -> false;
                    };
                    if (legal) targets.add(new AbilityTarget(i, candidate.card.getName() + " · Level " + candidate.card.getRank()));
                }
            }
            default -> { }
        }
        return List.copyOf(targets);
    }

    private void validateAbility(Side side, int lane, int target) {
        checkLane(lane);
        if (abilityTargets(side, lane).stream().noneMatch(choice -> choice.value() == target))
            throw new IllegalArgumentException("This monster effect is unavailable or its target is no longer legal.");
    }

    private void activateAbility(Side side, int lane, int target) {
        validateAbility(side, lane, target);
        Unit unit = side.field[lane];
        Effect effect = activeEffect(unit);
        Side opponent = other(side);
        int power = unit.card.getEffectStrength();
        unit.ready = false;
        unit.switched = true;
        side.activatedEffects.add(effect);
        damage(side, effect.getActivationCost(), unit.card.getName() + " effect cost");
        event(EventType.EFFECT, side, lane, target, unit.card, power, unit.card.getName() + " activates " + effect.name() + ".");
        switch (effect) {
            case FORTIFY -> {
                side.field[target].fortify = power;
                event(EventType.EFFECT, side, target, lane, side.field[target].card, power,
                    side.field[target].card.getName() + " gains " + power + " DEF until its next battle.");
            }
            case PIN -> {
                reposition(opponent.field[target], Stance.GUARD);
                opponent.field[target].switched = true;
                event(EventType.STANCE, opponent, target, lane, opponent.field[target].card, 0,
                    opponent.field[target].card.getName() + " changes to Defense Position.");
            }
            case HEX -> {
                opponent.field[target].silenced = true;
                event(EventType.EFFECT, opponent, target, lane, opponent.field[target].card, 0,
                    opponent.field[target].card.getName() + "'s effect is negated until its next battle.");
            }
            case SCOUR -> destroySupport(opponent, target, lane, unit.card, false);
            case FOCUS -> { side.channelUsed = true; draw(side); }
            default -> throw new IllegalStateException("Unknown activated monster effect.");
        }
    }

    private void rivalActivateEffects() {
        // The rival follows the same target validation and costs as the player.
        for (int lane = 0; lane < rival.field.length; lane++) {
            List<AbilityTarget> targets = abilityTargets(rival, lane);
            if (targets.isEmpty()) continue;
            Unit unit = rival.field[lane];
            if (unit.stance == Stance.STRIKE && Arrays.stream(player.field).allMatch(Objects::isNull)) continue;
            if (rival.hp <= unit.card.getEffect().getActivationCost() + 400) continue;
            activateAbility(rival, lane, targets.getFirst().value());
        }
    }

    private void validateDeploy(Side side, int lane, int index, Stance stance, int tributeMask) {
        checkLane(lane);
        if (stance == null || index < 0 || index >= side.hand.size() || side.hand.get(index).isSupport()) {
            throw new IllegalArgumentException("Choose a monster from your hand and a monster zone.");
        }
        Card card = side.hand.get(index);
        if (!rules.tacticalDuel()) {
            if (side.field[lane] != null || energyCost(card) > side.energy) throw new IllegalArgumentException("Select an open zone and an affordable monster.");
            return;
        }
        if (specialSummon(side, card)) {
            if (side.field[lane] != null || tributeMask > 0) throw new IllegalArgumentException("Special summon needs an empty zone and no tribute.");
            return;
        }
        if (side.normalUsed) throw new IllegalArgumentException("Your normal summon has already been used this turn.");
        int mask = tributeMask < 0 ? bestTributes(side, lane, card.getTributeCount()) : tributeMask;
        if (!validTributes(side, lane, card.getTributeCount(), mask))
            throw new IllegalArgumentException("Choose exactly " + card.getTributeCount() + " occupied tribute zones; the destination must be free afterwards.");
    }

    private boolean specialSummon(Side side, Card card) {
        return rules.tacticalDuel() && !side.specialUsed && !card.isSupport() && card.getRank() <= 3
            && (card.getElementFamilyKey().equals(side.specialElement)
                || card.getEffect() == Effect.FAMILIAR && hasMonster(side, card.getElementFamilyKey(), null));
    }

    private boolean validTributes(Side side, int lane, int required, int mask) {
        if (mask < 0 || mask >= (1 << side.field.length) || Integer.bitCount(mask) != required) return false;
        for (int i = 0; i < side.field.length; i++) if ((mask & (1 << i)) != 0 && side.field[i] == null) return false;
        return side.field[lane] == null || (mask & (1 << lane)) != 0;
    }

    private int bestTributes(Side side, int lane, int required) {
        int best = -1, lowest = Integer.MAX_VALUE;
        for (int mask = 0; mask < (1 << side.field.length); mask++) {
            if (!validTributes(side, lane, required, mask)) continue;
            int weight = 0;
            for (int i = 0; i < side.field.length; i++) if ((mask & (1 << i)) != 0)
                weight += Math.max(side.field[i].card.getAttack(), side.field[i].card.getDefense());
            if (weight < lowest) { lowest = weight; best = mask; }
        }
        return best;
    }

    private List<Integer> summonZones(Side side, Card card) {
        if (card.isSupport()) return List.of();
        boolean special = specialSummon(side, card);
        if (!rules.tacticalDuel()) return java.util.stream.IntStream.range(0, rules.lanes()).filter(i -> side.field[i] == null && energyCost(card) <= side.energy).boxed().toList();
        if (!special && side.normalUsed) return List.of();
        return java.util.stream.IntStream.range(0, rules.lanes())
            .filter(i -> special ? side.field[i] == null : bestTributes(side, i, card.getTributeCount()) >= 0).boxed().toList();
    }

    private void deploy(Side side, int lane, int index, Stance stance) { deploy(side, lane, index, stance, -1); }

    private void deploy(Side side, int lane, int index, Stance stance, int tributeMask) {
        validateDeploy(side, lane, index, stance, tributeMask);
        Card card = side.hand.remove(index);
        boolean special = specialSummon(side, card);
        int cost = rules.tacticalDuel() ? (special ? 0 : card.getTributeCount()) : energyCost(card);
        boolean offeringUsed = false;
        if (rules.tacticalDuel()) {
            if (special) side.specialUsed = true;
            else {
                side.normalUsed = true;
                int mask = tributeMask < 0 ? bestTributes(side, lane, cost) : tributeMask;
                for (int i = 0; i < side.field.length; i++) if ((mask & (1 << i)) != 0) {
                    offeringUsed |= activeEffect(side.field[i]) == Effect.OFFERING;
                    Card offering = side.field[i].card;
                    side.field[i] = null;
                    side.fallen.add(offering);
                    event(EventType.RETREAT, side, i, lane, offering, 0, side.label + " tributes " + offering.getName() + ".");
                }
            }
        } else side.energy -= cost;
        Unit unit = new Unit(card, stance);
        if (rules.tacticalDuel()) { unit.ready = true; unit.switched = true; }
        Integer pendingRally = side.rallies.remove(card.getElementFamilyKey());
        if (pendingRally != null) unit.rally = pendingRally;
        side.field[lane] = unit;
        if (rules.tacticalDuel() && !special && cost > 0 && activeEffect(unit) == Effect.TRIBUTE_RALLY
                && matchingAlly(unit, side, false, false)) {
            unit.rally = Math.max(unit.rally, card.getEffectStrength());
        }
        event(EventType.DEPLOY, side, lane, -1, card, cost, rules.tacticalDuel()
            ? side.label + (special ? " special summons " : cost > 0 ? " tribute summons " : " summons ") + card.getName() + "."
            : side.label + " deploys " + card.getName() + " for " + cost + " energy.");
        if (unit.rally > 0) event(EventType.EFFECT, side, lane, -1, card, unit.rally, card.getName() + " receives Rally +" + unit.rally + " ATK for its next clash.");
        triggerDeploymentTrap(side, unit, lane);
        if (offeringUsed && side.hp > 0 && !side.channelUsed && !side.deck.isEmpty() && side.hand.size() < rules.handLimit()) {
            side.channelUsed = true;
            if (side == player) undo.clear();
            event(EventType.EFFECT, side, lane, -1, card, 1, "Tributed monster's Offering effect draws a card.");
            draw(side);
        }
        if (!checkFinish("Core depleted")) onDeployment(side, unit, lane);
    }

    private void onDeployment(Side side, Unit unit, int lane) {
        Card card = unit.card;
        if (rules.tacticalDuel() && card.getEffect() == Effect.LOCKDOWN && !side.lockdownUsed
                && (card.getTributeCount() > 0 || matchingAlly(unit, side, false, false))) {
            Side opposing = other(side);
            int target = strongestUnweakened(opposing, card.getEffectStrength());
            if (target >= 0) {
                Unit foe = opposing.field[target];
                reposition(foe, Stance.GUARD); foe.weaken = card.getEffectStrength(); foe.switched = true;
                side.lockdownUsed = true;
                if (side == player) undo.clear();
                event(EventType.EFFECT, opposing, target, lane, foe.card, foe.weaken, card.getName() + " forces " + foe.card.getName() + " into Guard and weakens it.");
            }
        }
        if (rules.tacticalDuel() && card.getEffect() == Effect.PURGE && !side.breachUsed) {
            Side opposing = other(side);
            if (card.getTributeCount() > 0 || matchingAlly(unit, side, false, false)) {
                for (int i = 0; i < SUPPORT_SLOTS; i++) if (opposing.support[i] != null) {
                    side.breachUsed = true;
                    if (side == player) undo.clear();
                    destroySupport(opposing, i, lane, card, false);
                    break;
                }
            }
        }
        if (!matchingAlly(unit, side, false, false)) return;
        if (rules.tacticalDuel() && card.getEffect() == Effect.WELLSPRING && !side.wellspringUsed && side.hp < rules.startingHp()) {
            side.wellspringUsed = true;
            if (side == player) undo.clear();
            heal(side, card, card.getEffectStrength());
        }
        if (card.getEffect() == Effect.CHANNEL && !side.channelUsed
                && !side.deck.isEmpty() && side.hand.size() < rules.handLimit()) {
            side.channelUsed = true;
            // Revealed draws are irreversible; placement without a revealed effect remains undoable.
            if (side == player) undo.clear();
            event(EventType.EFFECT, side, lane, -1, card, 1, card.getName() + " channels its matching ally to draw a card.");
            draw(side);
        } else if ((card.getEffect() == Effect.SEARCH || card.getEffect() == Effect.RELAY) && !side.channelUsed
                && side.hand.size() < rules.handLimit()) {
            // Search only your own deck, once per turn shared with Channel.
            for (Iterator<Card> it = side.deck.iterator(); it.hasNext();) {
                Card candidate = it.next();
                boolean valid = card.getEffect() == Effect.RELAY ? candidate.isSupport()
                    : !candidate.isSupport() && candidate.getRank() <= card.getEffectStrength();
                if (!valid || !(rules.tacticalDuel() && card.getEffect() == Effect.RELAY)
                        && !candidate.getSupportThemeKey().equals(card.getElementFamilyKey())) continue;
                it.remove();
                side.hand.add(candidate);
                side.channelUsed = true;
                if (side == player) undo.clear();
                event(EventType.EFFECT, side, lane, -1, card, 1, card.getName() + (card.getEffect() == Effect.RELAY ? (rules.tacticalDuel() ? " searches a Magic or Trap." : " searches matching support.") : " searches a matching low-level creature."));
                event(EventType.DRAW, side, -1, -1, null, 1, side.label + " adds a searched card to hand.");
                break;
            }
        } else if (card.getEffect() == Effect.REFUND && !side.refundUsed && rules.tacticalDuel()) {
            side.refundUsed = true;
            side.specialElement = card.getElementFamilyKey();
            event(EventType.EFFECT, side, lane, -1, card, 1, card.getName() + " enables a matching low-level special summon this turn.");
        } else if (card.getEffect() == Effect.REFUND && !side.refundUsed && side.energy < side.capacity) {
            int restored = Math.min(card.getEffectStrength(), side.capacity - side.energy);
            side.refundUsed = true;
            side.energy += restored;
            event(EventType.ENERGY, side, lane, -1, card, restored, card.getName() + " restores " + restored + " energy.");
        } else if (card.getEffect() == Effect.RECALL && !side.recallUsed && (rules.tacticalDuel() ? side.hp > 400 : side.energy >= 1)) {
            Side opponent = other(side);
            if (opponent.hand.size() >= rules.handLimit()) return;
            int target = -1;
            for (int i = 0; i < opponent.field.length; i++) {
                Unit foe = opponent.field[i];
                if (foe == null || foe.card.getRank() > card.getEffectStrength() || anchored(foe, opponent)) continue;
                if (target < 0 || foe.card.getRank() > opponent.field[target].card.getRank()
                    || foe.card.getRank() == opponent.field[target].card.getRank()
                       && foe.card.getAttack() > opponent.field[target].card.getAttack()) target = i;
            }
            if (target < 0) return;
            Card returned = opponent.field[target].card;
            opponent.field[target] = null;
            opponent.hand.add(returned);
            side.recallUsed = true;
            if (rules.tacticalDuel()) damage(side, 400, "Recall cost"); else side.energy--;
            if (side == player) undo.clear();
            event(EventType.RECALL, opponent, target, lane, returned, 0, card.getName() + " returns " + returned.getName() + " to its controller's hand.");
        }
    }

    private static boolean matchingAlly(Unit unit, Side side, boolean type, boolean guard) {
        return Arrays.stream(side.field).anyMatch(ally -> ally != null && ally != unit
            && (!guard || ally.stance == Stance.GUARD)
            && (type ? ally.card.getCreatureType().equals(unit.card.getCreatureType())
                     : ally.card.getElementFamilyKey().equals(unit.card.getElementFamilyKey())));
    }

    private static boolean hasMonster(Side side, String element, Stance stance) {
        return Arrays.stream(side.field).anyMatch(unit -> unit != null
            && unit.card.getElementFamilyKey().equals(element)
            && (stance == null || unit.stance == stance));
    }

    private static boolean prepared(Side side) {
        return Arrays.stream(side.support).anyMatch(Objects::nonNull);
    }

    private void validateRetreat(Side side, int lane) {
        checkLane(lane);
        if (rules.tacticalDuel()) throw new IllegalArgumentException("Use a tribute summon to replace a monster.");
        if (side.retreatUsed || side.energy < 1 || side.field[lane] == null || !side.field[lane].ready)
            throw new IllegalArgumentException("Withdraw one ready monster during deployment for 1 energy.");
    }

    private void retreat(Side side, int lane) {
        validateRetreat(side, lane);
        Card card = side.field[lane].card;
        side.field[lane] = null;
        side.fallen.add(card);
        side.energy--;
        side.retreatUsed = true;
        // Withdrawal is voluntary and does not trigger destruction effects.
        event(EventType.RETREAT, side, lane, -1, card, 1, side.label + " withdraws " + card.getName() + " to discard for 1 energy.");
    }

    private void validateSwitch(Side side, int lane) {
        checkLane(lane);
        Unit unit = side.field[lane];
        if (unit == null || !unit.ready || unit.switched) throw new IllegalArgumentException("Only a ready creature may change position, once per turn.");
    }

    private void switchStance(Side side, int lane) {
        validateSwitch(side, lane);
        Unit unit = side.field[lane];
        reposition(unit, unit.stance == Stance.STRIKE ? Stance.GUARD : Stance.STRIKE);
        unit.switched = true;
        event(EventType.STANCE, side, lane, -1, unit.card, 0, unit.card.getName() + " switches to " + unit.stance.name().toLowerCase(Locale.ROOT) + ".");
    }

    private static void reposition(Unit unit, Stance stance) {
        if (unit.stance != stance) unit.repositioned = true;
        unit.stance = stance;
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
        return tactic.isPersistent();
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
        if (!card.isSupport() || (!rules.tacticalDuel() && side.energy < energyCost(card)) || emptySupport(side) < 0) return false;
        ArenaTactic tactic = card.getTactic();
        if (rules.tacticalDuel() && tactic.getKind() == ArenaTactic.Kind.MAGIC && side.magicUsed.contains(tactic)) return false;
        if (staysOnField(tactic) && supportIndex(side, tactic) >= 0) return false;
        return switch (tactic) {
            case MENDING_SIGIL -> side.hp < rules.startingHp();
            case TIDAL_INSIGHT -> !side.insightUsed && !side.deck.isEmpty() && side.hand.size() - 1 < rules.handLimit();
            case CINDER_COVENANT -> rules.tacticalDuel() ? occupied(side) >= 2 && Arrays.stream(side.field).anyMatch(u -> u != null && u.stance == Stance.STRIKE && u.rally < (element(u,"ember") ? 350 : 200))
                : allies(side, "ember") >= 2 && Arrays.stream(side.field).anyMatch(u -> element(u, "ember") && u.rally < tactic.getPower());
            case CURRENT_COMPASS -> !side.channelUsed && (rules.tacticalDuel() || hasMonster(side, "tide", null))
                && side.deck.stream().anyMatch(c -> matchingMonster(c, hasMonster(side,"tide",null) ? "tide" : "", hasMonster(side,"tide",null) ? tactic.getPower() : 2));
            case MIST_GATE -> (hasMonster(side, "tide", null) || rules.tacticalDuel() && side.hp > 350) && !side.recallUsed
                && returnTarget(other(side), hasMonster(side,"tide",null) ? tactic.getPower() : 2) >= 0;
            case GRAVE_LANTERN -> canRecover(side, rules.tacticalDuel() ? "" : "hollow", tactic.getPower());
            case THORN_REBIRTH -> hasMonster(side, "ironwood", Stance.GUARD) && canRecover(side, "ironwood", tactic.getPower());
            case VEIL_PACT -> (hasMonster(side, "hollow", null) || rules.tacticalDuel() && side.hp > 400) && strongestUnweakened(other(side), tactic.getPower()) >= 0;
            default -> true;
        };
    }

    private List<Integer> tacticTargets(Side side, ArenaTactic tactic) {
        Side foe = other(side);
        if (tactic == ArenaTactic.EMBER_PULSE && (!rules.tacticalDuel() || side.hp > 500))
            return java.util.stream.IntStream.range(0, SUPPORT_SLOTS).filter(i -> foe.support[i] != null).boxed().toList();
        if (rules.tacticalDuel() && tactic == ArenaTactic.MIST_GATE) {
            int max = hasMonster(side,"tide",null) ? tactic.getPower() : 2;
            return java.util.stream.IntStream.range(0, rules.lanes()).filter(i -> foe.field[i] != null && foe.field[i].card.getRank() <= max && !anchored(foe.field[i],foe)).boxed().toList();
        }
        if (rules.tacticalDuel() && tactic == ArenaTactic.VEIL_PACT)
            return java.util.stream.IntStream.range(0, rules.lanes()).filter(i -> foe.field[i] != null && foe.field[i].weaken < tactic.getPower()).boxed().toList();
        return List.of();
    }

    /** A search lists eligible identities, never the order of cards in the shuffled deck. */
    private List<Card> tacticChoices(Side side, ArenaTactic tactic) {
        if (!rules.tacticalDuel()) return List.of();
        Collection<Card> pool;
        String element;
        int level;
        switch (tactic) {
            case CURRENT_COMPASS -> {
                pool = side.deck;
                boolean tide = hasMonster(side, "tide", null);
                element = tide ? "tide" : "";
                level = tide ? tactic.getPower() : 2;
            }
            case GRAVE_LANTERN -> { pool = side.fallen; element = ""; level = tactic.getPower(); }
            case THORN_REBIRTH -> { pool = side.fallen; element = "ironwood"; level = tactic.getPower(); }
            default -> { return List.of(); }
        }
        List<Card> choices = new ArrayList<>();
        pool.stream().filter(card -> matchingMonster(card, element, level))
            .sorted(Comparator.comparing(Card::getName).thenComparingInt(Card::getArtIndex))
            .forEach(card -> { if (choices.stream().noneMatch(existing -> sameDesign(existing, card))) choices.add(card); });
        return List.copyOf(choices);
    }

    private List<AbilityTarget> tacticChoiceViews(Side side, ArenaTactic tactic) {
        List<Card> choices = tacticChoices(side, tactic);
        return java.util.stream.IntStream.range(0, choices.size())
            .mapToObj(i -> new AbilityTarget(i, choices.get(i).getName() + " · Level " + choices.get(i).getRank())).toList();
    }
    private static boolean element(Unit unit, String key) {
        return unit != null && unit.card.getElementFamilyKey().equals(key);
    }

    private static long allies(Side side, String key) {
        return Arrays.stream(side.field).filter(u -> element(u, key)).count();
    }

    private static boolean matchingMonster(Card c, String key, int level) {
        return !c.isSupport() && (key.isEmpty() || c.getElementFamilyKey().equals(key)) && c.getRank() <= level;
    }

    private static boolean anchored(Unit unit, Side side) {
        return unit != null && activeEffect(unit) == Effect.ANCHOR && unit.stance == Stance.GUARD
            && matchingAlly(unit, side, false, false);
    }

    private int returnTarget(Side side, int level) {
        if (side.hand.size() >= rules.handLimit()) return -1;
        int target = -1;
        for (int i = 0; i < side.field.length; i++) {
            Unit u = side.field[i];
            if (u == null || u.card.getRank() > level || anchored(u, side)) continue;
            if (target < 0 || u.card.getRank() > side.field[target].card.getRank()
                || u.card.getRank() == side.field[target].card.getRank() && u.card.getAttack() > side.field[target].card.getAttack()) target = i;
        }
        return target;
    }

    private boolean canRecover(Side side, String key, int level) {
        return side.recoveryRound != round && side.fallen.stream().anyMatch(c -> matchingMonster(c, key, level));
    }

    private void recoverSpell(Side side, Card spell, String key, int level, int lane, int target) {
        Card chosen = target >= 0 ? tacticChoices(side, spell.getTactic()).get(target) : null;
        for (int i = side.fallen.size() - 1; i >= 0; i--) {
            if (!matchingMonster(side.fallen.get(i), key, level)) continue;
            if (chosen != null && !sameDesign(chosen, side.fallen.get(i))) continue;
            Card restored = side.fallen.remove(i);
            if (rules.tacticalDuel() && spell.getTactic() == ArenaTactic.GRAVE_LANTERN && hasMonster(side,"hollow",null)
                    && restored.getElementFamilyKey().equals("hollow") && !side.specialUsed && emptyZone(side) >= 0) {
                int zone = emptyZone(side); Unit revived = new Unit(restored, Stance.GUARD); revived.switched = true;
                side.field[zone] = revived; side.specialUsed = true;
                event(EventType.DEPLOY, side, zone, -1, restored, 0, spell.getName() + " revives " + restored.getName() + " in Guard.");
            } else side.hand.add(restored);
            side.recoveryRound = round;
            event(EventType.EFFECT, side, lane, -1, spell, 1, spell.getName() + " recovers " + restored.getName() + ".");
            return;
        }
    }

    private static int strongestUnweakened(Side side, int strength) {
        int target = -1;
        for (int i = 0; i < side.field.length; i++) {
            Unit u = side.field[i];
            if (u == null || u.weaken >= strength) continue;
            if (target < 0 || Math.max(u.card.getAttack(), u.card.getDefense()) >
                    Math.max(side.field[target].card.getAttack(), side.field[target].card.getDefense())) target = i;
        }
        return target;
    }

    private int armedSlot(Side side, ArenaTactic tactic) {
        int slot = supportIndex(side, tactic);
        return slot >= 0 && side.trapArmed[slot] ? slot : -1;
    }

    private Card revealTrap(Side side, int slot, int lane) {
        Card trap = side.support[slot];
        consumeSupport(side, slot);
        event(EventType.TRAP_TRIGGER, side, slot, lane, trap, 0, side.label + " reveals " + trap.getName() + ".");
        undo.clear(); // A revealed opponent trap or reaction cannot be rewound.
        return trap;
    }

    private void triggerDeploymentTrap(Side deploying, Unit unit, int lane) {
        Side opponent = other(deploying);
        int slot = armedSlot(opponent, ArenaTactic.PHANTOM_TOLL);
        if (slot < 0 || unit.card.getRank() < (hasMonster(opponent, "hollow", null) ? 5 : rules.tacticalDuel() ? 7 : 99)) return;
        Card trap = revealTrap(opponent, slot, lane);
        unit.weaken = Math.max(unit.weaken, trap.getTactic().getSynergyPower());
        damage(deploying, trap.getTactic().getPower(), trap.getName());
        event(EventType.EFFECT, deploying, lane, -1, unit.card, unit.weaken, trap.getName() + " weakens " + unit.card.getName() + ".");
    }

    private void destroySupport(Side opponent, int target, int lane, Card source, boolean magic) {
        if (magic) {
            int counter = armedSlot(opponent, ArenaTactic.FURNACE_ECHO);
            if (counter >= 0) {
                Card trap = revealTrap(opponent, counter, lane);
                damage(other(opponent), trap.getTactic().getPower(), trap.getName());
                event(EventType.EFFECT, opponent, counter, target, trap, 0, trap.getName() + " cancels support destruction.");
                return;
            }
        }
        Card removed = opponent.support[target];
        consumeSupport(opponent, target);
        event(EventType.SUPPORT_BREAK, opponent, target, lane, removed, 0,
            source.getName() + " destroys " + removed.getName() + " without activating it.");
    }

    private void validateTactic(Side side, int lane, int index, int target) {
        if (lane < 0 || lane >= SUPPORT_SLOTS || side.support[lane] != null || index < 0
            || index >= side.hand.size() || !canPlayTactic(side, side.hand.get(index))) {
            throw new IllegalArgumentException("Choose a legal Magic or Trap and an open support zone. Check its activation conditions.");
        }
        ArenaTactic tactic = side.hand.get(index).getTactic();
        if (target != -1) {
            if (tactic == ArenaTactic.EMBER_PULSE) {
                if (target < 0 || target >= SUPPORT_SLOTS || other(side).support[target] == null || rules.tacticalDuel() && side.hp <= 500)
                    throw new IllegalArgumentException("Select an occupied opposing support zone; destruction requires more than 500 HP.");
            } else if (rules.tacticalDuel() && (tactic == ArenaTactic.MIST_GATE || tactic == ArenaTactic.VEIL_PACT)) {
                checkLane(target);
                Unit unit = other(side).field[target];
                if (unit == null || tactic == ArenaTactic.MIST_GATE && (unit.card.getRank() > (hasMonster(side,"tide",null) ? tactic.getPower() : 2) || anchored(unit, other(side)))
                        || tactic == ArenaTactic.VEIL_PACT && unit.weaken >= tactic.getPower())
                    throw new IllegalArgumentException("Select a legal opposing monster.");
            } else if (rules.tacticalDuel() && (tactic == ArenaTactic.CURRENT_COMPASS
                    || tactic == ArenaTactic.GRAVE_LANTERN || tactic == ArenaTactic.THORN_REBIRTH)) {
                if (target < 0 || target >= tacticChoices(side, tactic).size())
                    throw new IllegalArgumentException("Choose an available monster for this effect.");
            } else throw new IllegalArgumentException("This card does not target a zone.");
        }
    }

    private void validateTrapMode(Side side, int slot) {
        if (slot < 0 || slot >= SUPPORT_SLOTS || side.support[slot] == null
                || side.support[slot].getTactic().getKind() != ArenaTactic.Kind.TRAP)
            throw new IllegalArgumentException("Select your own set trap.");
    }

    private void toggleTrap(Side side, int slot) {
        side.trapArmed[slot] = !side.trapArmed[slot];
        event(EventType.TRAP_MODE, side, slot, -1, side.support[slot], 0,
            side.support[slot].getName() + (side.trapArmed[slot] ? " is armed." : " is held for a later turn."));
    }

    private void consumeSupport(Side side, int slot) {
        side.fallen.add(side.support[slot]);
        side.support[slot] = null;
        side.trapArmed[slot] = false;
    }
    private void playTactic(Side side, int lane, int index, int target) {
        validateTactic(side, lane, index, target);
        Card card = side.hand.remove(index);
        ArenaTactic tactic = card.getTactic();
        if (!rules.tacticalDuel()) side.energy -= tactic.getCost();
        side.support[lane] = card;
        if (tactic.getKind() == ArenaTactic.Kind.TRAP) {
            side.trapArmed[lane] = true;
            // Neither card name nor art index is exposed to the other player until activation.
            event(EventType.TRAP_SET, side, lane, -1, side == player ? card : null, 0, side.label + " sets a hidden trap.");
            return;
        }
        side.magicUsed.add(tactic);
        event(EventType.MAGIC, side, lane, -1, card, 0, side.label + " activates " + card.getName() + ".");
        switch (tactic) {
            case MENDING_SIGIL -> {
                heal(side, card, tactic.power(hasMonster(side, "tide", Stance.GUARD)));
            }
            case TIDAL_INSIGHT -> {
                boolean synergy = hasMonster(side, "tide", null) && !side.channelUsed && (rules.tacticalDuel() ? side.hp > 700 : side.energy >= 1)
                    && side.deck.size() >= 2 && side.hand.size() <= rules.handLimit() - 2;
                int count = tactic.power(synergy);
                side.insightUsed = true;
                if (synergy) { side.channelUsed = true; if (rules.tacticalDuel()) damage(side, 700, "Insight cost"); else side.energy--; }
                for (int i = 0; i < count && !side.deck.isEmpty() && side.hand.size() < rules.handLimit(); i++) draw(side);
            }
            case EMBER_PULSE -> {
                Side opponent = other(side);
                if (target == -1) damage(opponent, tactic.power(hasMonster(side, "ember", Stance.STRIKE)), card.getName());
                else {
                    if (rules.tacticalDuel()) damage(side, 500, "Support removal cost");
                    destroySupport(opponent, target, lane, card, true);
                }
            }
            case CINDER_COVENANT -> {
                for (int i = 0; i < side.field.length; i++) {
                    Unit ally = side.field[i];
                    if (rules.tacticalDuel() ? ally == null || ally.stance != Stance.STRIKE : !element(ally,"ember")) continue;
                    ally.rally = Math.max(ally.rally, rules.tacticalDuel() && !element(ally,"ember") ? 200 : tactic.getPower());
                    event(EventType.EFFECT, side, i, -1, ally.card, ally.rally, card.getName() + " empowers " + ally.card.getName() + ".");
                }
            }
            case CURRENT_COMPASS -> {
                Card chosen = target >= 0 ? tacticChoices(side, tactic).get(target) : null;
                for (Iterator<Card> it = side.deck.iterator(); it.hasNext();) {
                    Card candidate = it.next();
                    boolean tide = hasMonster(side,"tide",null);
                    if (!matchingMonster(candidate, tide ? "tide" : "", tide ? tactic.getPower() : 2)) continue;
                    if (chosen != null && !sameDesign(candidate, chosen)) continue;
                    it.remove(); side.hand.add(candidate); side.channelUsed = true;
                    event(EventType.DRAW, side, -1, -1, candidate, 1, side.label + " adds " + candidate.getName() + " from the Deck to hand.");
                    break;
                }
            }
            case MIST_GATE -> {
                Side opponent = other(side);
                boolean tide = hasMonster(side,"tide",null);
                if (rules.tacticalDuel() && !tide) damage(side,350,"Mist Gate cost");
                int chosen = rules.tacticalDuel() && target >= 0 ? target : returnTarget(opponent, tide ? tactic.getPower() : 2);
                Card returned = opponent.field[chosen].card;
                opponent.field[chosen] = null; opponent.hand.add(returned); side.recallUsed = true;
                event(EventType.RECALL, opponent, chosen, lane, returned, 0, card.getName() + " returns " + returned.getName() + ".");
            }
            case GRAVE_LANTERN -> recoverSpell(side, card, rules.tacticalDuel() ? "" : "hollow", tactic.getPower(), lane, target);
            case THORN_REBIRTH -> {
                recoverSpell(side, card, "ironwood", tactic.getPower(), lane, target);
                heal(side, card, tactic.getSynergyPower());
            }
            case VEIL_PACT -> {
                Side opponent = other(side);
                if (rules.tacticalDuel() && !hasMonster(side,"hollow",null)) damage(side,400,"Veil Pact cost");
                int chosen = rules.tacticalDuel() && target >= 0 ? target : strongestUnweakened(opponent, tactic.getPower());
                Unit weakened = opponent.field[chosen]; weakened.weaken = tactic.getPower();
                if (rules.tacticalDuel()) { weakened.silenced = true; reposition(weakened, Stance.GUARD); weakened.switched = true; }
                event(EventType.EFFECT, opponent, chosen, lane, weakened.card, tactic.getPower(), card.getName() + " weakens " + weakened.card.getName() + ".");
            }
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
                case TIDAL_INSIGHT -> (hasMonster(rival, "tide", null) || rival.hand.size() >= rules.handLimit() - 1) && !rival.deck.isEmpty();
                case EMBER_PULSE -> pulseTarget() >= 0 || hasMonster(rival, "ember", Stance.STRIKE) || player.hp <= tactic.getPower();
                case AEGIS_SEAL, MIRROR_WARD -> occupied(player) > 0 && occupied(rival) <= 1;
                case SNARE_RUNE -> occupied(player) > 0 && occupied(rival) > 0;
                case THORN_REBUKE -> occupied(player) > 0 && Arrays.stream(rival.field)
                    .anyMatch(u -> u != null && u.stance == Stance.GUARD);
                case FORGED_MOMENTUM -> (rules.tacticalDuel() ? Arrays.stream(rival.field).anyMatch(u -> u != null && u.stance == Stance.STRIKE) : hasMonster(rival, "ember", Stance.STRIKE))
                    && Arrays.stream(player.field).anyMatch(u -> u != null && u.stance == Stance.GUARD);
                case CINDER_COVENANT -> rules.tacticalDuel() ? occupied(rival) >= 2 : allies(rival, "ember") >= 2;
                case CURRENT_COMPASS -> (rules.tacticalDuel() || hasMonster(rival, "tide", null)) && rival.hand.size() <= 4;
                case MIST_GATE, VEIL_PACT -> occupied(player) > 0;
                case GRAVE_LANTERN, THORN_REBIRTH -> rival.hand.size() <= 4;
                case VERDANT_BULWARK -> hasMonster(rival, "ironwood", Stance.GUARD);
                case ASHEN_AMBUSH -> (rules.tacticalDuel() || hasMonster(rival, "ember", null)) && occupied(player) > 0;
                case FURNACE_ECHO -> Arrays.stream(rival.support).anyMatch(Objects::nonNull);
                case RIPTIDE_BIND -> Arrays.stream(player.field).anyMatch(u -> u != null && u.card.getRank() >= (hasMonster(rival,"tide",null) ? 4 : rules.tacticalDuel() ? 7 : 99));
                case UNDERTOW_GATE -> hasMonster(rival, "tide", Stance.GUARD)
                    && Arrays.stream(player.field).anyMatch(u -> u != null && u.card.getRank() <= 3);
                case PHANTOM_TOLL -> (rules.tacticalDuel() || hasMonster(rival, "hollow", null)) && round >= 2;
                case CRYPT_REVERSAL -> (rules.tacticalDuel() || hasMonster(rival, "hollow", null)) && occupied(player) > 0;
                case ROOTSNARE -> hasMonster(rival, "ironwood", Stance.GUARD) && occupied(player) > 0;
                case CANOPY_SANCTUARY -> (rules.tacticalDuel() ? Arrays.stream(rival.field).anyMatch(u -> u != null && u.stance == Stance.GUARD) : hasMonster(rival,"ironwood",Stance.GUARD)) && occupied(player) > 0;
            };
            if (useful && canPlayTactic(rival, card) && (difficulty != ArenaDifficulty.EASY || random.nextBoolean())) {
                playTactic(rival, emptySupport(rival), i--, tactic == ArenaTactic.EMBER_PULSE ? pulseTarget() : -1);
            }
        }
    }

    private int pulseTarget() {
        if (player.hp <= ArenaTactic.EMBER_PULSE.power(hasMonster(rival, "ember", Stance.STRIKE)) || rules.tacticalDuel() && rival.hp <= 500) return -1;
        // Choose by public occupancy; never inspect the identity or armed state of a hidden trap.
        for (int i = 0; i < SUPPORT_SLOTS; i++) if (player.support[i] != null) return i;
        return -1;
    }

    private boolean hasTrap(Side side) {
        return Arrays.stream(side.support).anyMatch(c -> c != null && c.getTactic().getKind() == ArenaTactic.Kind.TRAP);
    }
    private ArenaTactic eligibleTrap(Side a, Side b, Unit source, Unit foe, int projectedDamage, int attack, int comparison) {
        boolean threatened = foe != null && (attack > comparison || attack == comparison && foe.stance == Stance.STRIKE);
        for (int i = 0; i < SUPPORT_SLOTS; i++) {
            Card c = b.support[i];
            if (c == null || !b.trapArmed[i] || c.getTactic().getKind() != ArenaTactic.Kind.TRAP) continue;
            ArenaTactic t = c.getTactic();
            boolean trigger = switch (t) {
                case SNARE_RUNE -> threatened;
                case THORN_REBUKE -> foe != null && foe.stance == Stance.GUARD;
                case AEGIS_SEAL -> projectedDamage > 0;
                case MIRROR_WARD -> foe == null && projectedDamage > 0;
                case ASHEN_AMBUSH -> rules.tacticalDuel()
                    ? threatened && attack > comparison && foe.card.getRank() <= 2
                        && source.card.getRank() <= (element(foe,"ember") ? 5 : 4)
                    : threatened && element(foe,"ember");
                case RIPTIDE_BIND -> source.card.getRank() >= (hasMonster(b,"tide",null) ? 4 : rules.tacticalDuel() ? 7 : 99);
                case UNDERTOW_GATE -> element(foe,"tide") && foe.stance == Stance.GUARD
                    && source.card.getRank() <= t.getPower() && a.hand.size() < rules.handLimit();
                case CRYPT_REVERSAL -> threatened && (element(foe,"hollow") || rules.tacticalDuel() && foe.card.getRank() <= 3);
                case ROOTSNARE -> threatened && element(foe,"ironwood") && foe.stance == Stance.GUARD;
                case CANOPY_SANCTUARY -> foe != null && foe.stance == Stance.GUARD && (rules.tacticalDuel() || element(foe,"ironwood"));
                default -> false; // Deployment and support-destruction reactions have separate windows.
            };
            if (trigger) return t;
        }
        return null;
    }

    private static int warChant(Side side, Unit source) {
        return Arrays.stream(side.support).anyMatch(c -> c != null && c.getTactic() == ArenaTactic.WAR_CHANT)
            ? ArenaTactic.WAR_CHANT.power(source.card.getElementFamilyKey().equals("ember")) : 0;
    }

    private boolean hasMomentum(Side side, Unit source, Unit foe) {
        return (rules.tacticalDuel() || element(source,"ember")) && foe != null && foe.stance == Stance.GUARD
            && supportIndex(side,ArenaTactic.FORGED_MOMENTUM) >= 0;
    }

    private int guardOverflow(Unit source, Unit foe, int difference, boolean momentum) {
        if (foe == null || foe.stance != Stance.GUARD) return 0;
        int cap = activeEffect(source) == Effect.PIERCE ? source.card.getEffectStrength() : 0;
        if (momentum) cap = Math.max(cap, element(source,"ember") ? ArenaTactic.FORGED_MOMENTUM.getSynergyPower() : 250);
        return Math.min(cap, Math.max(0, difference));
    }

    private int combatDamage(Unit source, Unit foe, int attack, int comparison, boolean momentum) {
        if (foe == null) return attack;
        return foe.stance == Stance.STRIKE ? Math.max(0, attack - comparison)
            : guardOverflow(source, foe, attack - comparison, momentum);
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
        int chant = warChant(a, source);
        boolean momentum = hasMomentum(a, source, foe);
        int momentumAttack = momentum ? (element(source,"ember") ? ArenaTactic.FORGED_MOMENTUM.getPower() : 150) : 0;
        int effectiveAttack = attack.attack + chant + momentumAttack;
        int projected = combatDamage(source, foe, effectiveAttack, comparison, momentum);
        ArenaTactic triggered = resolveTrap ? eligibleTrap(a, b, source, foe, projected, effectiveAttack, comparison) : null;
        if (triggered == ArenaTactic.SNARE_RUNE || !rules.tacticalDuel() && triggered == ArenaTactic.ASHEN_AMBUSH
                || triggered == ArenaTactic.RIPTIDE_BIND || triggered == ArenaTactic.ROOTSNARE)
            effectiveAttack = Math.max(0, effectiveAttack - triggered.getPower());
        if (!rules.tacticalDuel() && triggered == ArenaTactic.CRYPT_REVERSAL || triggered == ArenaTactic.CANOPY_SANCTUARY)
            comparison += triggered == ArenaTactic.CRYPT_REVERSAL && !element(foe,"hollow") ? 450 : triggered == ArenaTactic.CANOPY_SANCTUARY && !element(foe,"ironwood") ? 250 : triggered.getPower();
        if (triggered == ArenaTactic.THORN_REBUKE && foe.card.getElementFamilyKey().equals("ironwood"))
            effectiveAttack = Math.max(0, effectiveAttack - triggered.getSynergyPower());
        if (rules.tacticalDuel() && triggered == ArenaTactic.RIPTIDE_BIND) {
            return new AttackPreview(lane, target, source.card.getName(), foe == null ? "Rival core" : foe.card.getName(),
                effectiveAttack, comparison, foe == null ? "HP" : foe.stance == Stance.GUARD ? "DEF" : "ATK",
                false, false, 0, 0, "Attack interrupted", List.of(triggered.getLabel() + " interrupts the attack."), triggered);
        }
        int diff = effectiveAttack - comparison;
        boolean sourceFalls = foe != null && foe.stance == Stance.STRIKE && diff <= 0;
        boolean targetFalls = foe != null && (diff > 0 || (diff == 0 && foe.stance == Stance.STRIKE));
        if (rules.tacticalDuel() && triggered == ArenaTactic.CRYPT_REVERSAL) targetFalls = false;
        int toDefender = combatDamage(source, foe, effectiveAttack, comparison, momentum);
        // Guard wins against weaker attacks without destroying the attacker; cap counter-damage to avoid stall decks.
        int toAttacker = foe == null ? 0 : foe.stance == Stance.STRIKE ? Math.max(0, -diff)
            : rules.tacticalDuel() ? Math.max(0, -diff) : Math.min(400, Math.max(0, -diff));
        String result = foe == null ? "Direct strike" : targetFalls && sourceFalls ? "Both creatures fall"
            : targetFalls ? "Target defeated" : sourceFalls ? "Attacker defeated" : "Blocked";
        if (triggered == ArenaTactic.AEGIS_SEAL || triggered == ArenaTactic.MIRROR_WARD)
            toDefender = Math.max(0, toDefender - triggered.getPower());
        if (triggered == ArenaTactic.MIRROR_WARD) toAttacker += triggered.getSynergyPower();
        if (activeEffect(source) == Effect.OVERHEAT) toAttacker += 200;
        if (triggered == ArenaTactic.THORN_REBUKE) toAttacker += triggered.getPower();
        if (!rules.tacticalDuel() && triggered == ArenaTactic.ASHEN_AMBUSH && element(foe,"ember")) toAttacker += triggered.getSynergyPower();
        List<String> mods = new ArrayList<>(attack.modifiers);
        mods.addAll(defense.modifiers);
        if (chant > 0) mods.add("War Chant: +" + chant + " ATK");
        if (momentum) mods.add("Forged Momentum: +" + momentumAttack + " ATK and piercing.");
        if (activeEffect(source) == Effect.OVERHEAT) mods.add("Overheat: attacking costs 200 core HP.");
        if (foe != null && foe.stance == Stance.GUARD && diff < 0) mods.add(rules.tacticalDuel() ? "Guard counter: the ATK/DEF difference damages the attacker." : "Guard counter: up to 400 core damage.");
        if (guardOverflow(source, foe, diff, momentum) > 0) mods.add("Pierce: " + guardOverflow(source, foe, diff, momentum) + " overflow damage before traps.");
        if (targetFalls && retaliates(foe, b)) {
            toAttacker += foe.card.getEffectStrength();
            mods.add(foe.card.getName() + " - " + (activeEffect(foe) == Effect.SPARK ? "Spark" : "Backlash") + ": " + foe.card.getEffectStrength() + " core damage.");
        }
        if (sourceFalls && retaliates(source, a)) {
            toDefender += source.card.getEffectStrength();
            mods.add(source.card.getName() + " - " + (activeEffect(source) == Effect.SPARK ? "Spark" : "Backlash") + ": " + source.card.getEffectStrength() + " core damage.");
        }
        if (targetFalls && !sourceFalls && activeEffect(source) == Effect.DRAIN)
            mods.add(source.card.getName() + " — Drain: heal up to " + source.card.getEffectStrength() + " HP.");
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
        var ownModifiers = stats(unit, foe, a).modifiers;
        var rivalModifiers = foe == null ? List.<String>of() : stats(foe, unit, b).modifiers;
        int chant = warChant(a, unit);
        boolean momentum = hasMomentum(a, unit, foe);
        boolean bulwark = element(foe,"ironwood") && foe.stance == Stance.GUARD
            && supportIndex(b,ArenaTactic.VERDANT_BULWARK) >= 0;
        unit.ready = false;
        event(EventType.ATTACK, a, lane, target, unit.card, plan.attack(), unit.card.getName() + " attacks " + (foe == null ? b.label + "'s core" : foe.card.getName()) + ".");
        if (rules.tacticalDuel() && plan.triggeredTrap() == ArenaTactic.RIPTIDE_BIND) {
            revealTrap(b, supportIndex(b, plan.triggeredTrap()), lane);
            reposition(unit, Stance.GUARD);
            unit.switched = true;
            event(EventType.BLOCK, b, target, lane, null, 0, "Riptide Bind interrupts the attack and forces Guard.");
            return;
        }
        if (supportIndex(a, ArenaTactic.WAR_CHANT) >= 0) {
            int slot = supportIndex(a, ArenaTactic.WAR_CHANT);
            Card magic = a.support[slot];
            consumeSupport(a, slot);
            event(EventType.MAGIC, a, slot, target, magic, chant, "War Chant empowers the attack by " + chant + " ATK.");
        }
        if (momentum) consumeMagic(a, ArenaTactic.FORGED_MOMENTUM, target);
        if (bulwark) consumeMagic(b, ArenaTactic.VERDANT_BULWARK, lane);
        Card reactedTrap = plan.triggeredTrap() == null ? null : revealTrap(b, supportIndex(b, plan.triggeredTrap()), lane);
        for (String mod : ownModifiers) event(EventType.EFFECT, a, lane, target, unit.card, 0, mod);
        if (foe != null) for (String mod : rivalModifiers) event(EventType.EFFECT, b, target, lane, foe.card, 0, mod);
        unit.rally = 0; unit.weaken = 0; unit.fortify = 0; unit.repositioned = false;
        if (foe != null) { foe.rally = 0; foe.weaken = 0; foe.fortify = 0; foe.repositioned = false; }
        if (plan.damageToDefender() > 0) damage(b, plan.damageToDefender(), unit.card.getName());
        if (plan.damageToAttacker() > 0) damage(a, plan.damageToAttacker(), "Clash retaliation");
        if (plan.targetFalls()) fall(b, target);
        if (plan.sourceFalls()) fall(a, lane);
        if (plan.targetFalls() && !plan.sourceFalls() && activeEffect(unit) == Effect.DRAIN && a.hp > 0)
            heal(a, unit.card, unit.card.getEffectStrength());
        if (reactedTrap != null && !plan.sourceFalls() && reactedTrap.getTactic() == ArenaTactic.ROOTSNARE)
            unit.weaken = Math.max(unit.weaken, reactedTrap.getTactic().getSynergyPower());
        if (reactedTrap != null && !plan.sourceFalls() && reactedTrap.getTactic() == ArenaTactic.UNDERTOW_GATE
                && a.hand.size() < rules.handLimit()) {
            a.field[lane] = null; a.hand.add(unit.card);
            event(EventType.RECALL, a, lane, target, unit.card, 0, reactedTrap.getName() + " returns " + unit.card.getName() + " to hand.");
        }
        if (reactedTrap != null && reactedTrap.getTactic() == ArenaTactic.CANOPY_SANCTUARY && b.hp > 0 && element(foe,"ironwood"))
            heal(b, reactedTrap, reactedTrap.getTactic().getSynergyPower());
        if (plan.targetFalls() && !plan.sourceFalls() && activeEffect(unit) == Effect.BREACH && !a.breachUsed
                && matchingAlly(unit,a,false,false)) {
            for (int i = 0; i < SUPPORT_SLOTS; i++) if (b.support[i] != null) {
                a.breachUsed = true; destroySupport(b,i,lane,unit.card,false); break;
            }
        }
        if (rules.tacticalDuel() && reactedTrap != null && reactedTrap.getTactic() == ArenaTactic.ASHEN_AMBUSH
                && plan.targetFalls() && !plan.sourceFalls() && a.field[lane] == unit) {
            event(EventType.EFFECT, a, lane, target, unit.card, 0, reactedTrap.getName() + " destroys the attacker after battle.");
            fall(a, lane, false);
        }
        if (guardOverflow(unit, foe, plan.attack() - plan.opposing(), momentum) > 0)
            event(EventType.EFFECT, a, lane, target, unit.card, 0, unit.card.getName() + " pierces the Guard.");
        if (foe != null && !plan.targetFalls() && !plan.sourceFalls()) {
            event(EventType.BLOCK, b, target, lane, foe.card, 0, foe.card.getName() + " blocks the attack.");
        }
        unit.silenced = false;
        if (foe != null) foe.silenced = false;
        int result = foe == null ? (plan.damageToDefender() > 0 ? 1 : 0) : plan.targetFalls() == plan.sourceFalls() ? 0 : plan.targetFalls() ? 1 : -1;
        a.lastOutcome = result;
        b.lastOutcome = -result;
    }

    private void consumeMagic(Side side, ArenaTactic tactic, int target) {
        int slot = supportIndex(side, tactic);
        Card card = side.support[slot];
        consumeSupport(side, slot);
        event(EventType.MAGIC, side, slot, target, card, tactic.getPower(), card.getName() + " resolves.");
    }

    private void fall(Side side, int lane) { fall(side, lane, true); }

    private void fall(Side side, int lane, boolean byBattle) {
        Unit unit = side.field[lane];
        if (activeEffect(unit) == Effect.RALLY) {
            int bonus = side.rallies.merge(unit.card.getElementFamilyKey(), unit.card.getEffectStrength(), Math::max);
            event(EventType.EFFECT, side, lane, -1, unit.card, bonus, unit.card.getName() + " leaves a Rally bonus for the next matching ally.");
        }
        side.field[lane] = null;
        if (byBattle && retaliates(unit, side))
            event(EventType.EFFECT, side, lane, -1, unit.card, unit.card.getEffectStrength(), unit.card.getName() + " triggers " + (activeEffect(unit) == Effect.SPARK ? "Spark." : "Backlash."));
        if (activeEffect(unit) == Effect.RECLAIM || activeEffect(unit) == Effect.SALVAGE) reclaim(side, unit, lane);
        side.fallen.add(unit.card);
        event(EventType.FALLEN, side, lane, -1, unit.card, 0, unit.card.getName() + " falls.");
        if (byBattle && rules.tacticalDuel() && activeEffect(unit) == Effect.RECRUIT && side.recoveryRound != round && !side.specialUsed && side.hp > 0) {
            for (Iterator<Card> it = side.deck.iterator(); it.hasNext();) {
                Card recruited = it.next();
                if (!matchingMonster(recruited, unit.card.getElementFamilyKey(), unit.card.getEffectStrength()) || sameDesign(recruited, unit.card)) continue;
                it.remove(); side.recoveryRound = round; side.specialUsed = true;
                Unit replacement = new Unit(recruited, Stance.GUARD);
                replacement.switched = true;
                side.field[lane] = replacement;
                event(EventType.EFFECT, side, lane, -1, unit.card, 1, unit.card.getName() + " recruits a matching creature.");
                event(EventType.DEPLOY, side, lane, -1, recruited, 0, recruited.getName() + " arrives in Guard.");
                break;
            }
        }
    }

    private void reclaim(Side side, Unit unit, int lane) {
        if (side.recoveryRound == round || side.hand.size() >= rules.handLimit()) return;
        for (int i = side.fallen.size() - 1; i >= 0; i--) {
            Card candidate = side.fallen.get(i);
            boolean salvage = activeEffect(unit) == Effect.SALVAGE;
            if (!(rules.tacticalDuel() && salvage) && !candidate.getSupportThemeKey().equals(unit.card.getElementFamilyKey())
                || (salvage ? !candidate.isSupport() : candidate.isSupport()
                    || candidate.getRank() > unit.card.getEffectStrength() || sameDesign(candidate, unit.card))) continue;
            side.fallen.remove(i);
            side.hand.add(candidate);
            side.recoveryRound = round;
            event(EventType.EFFECT, side, lane, -1, unit.card, 1, unit.card.getName() + " recovers " + candidate.getName() + " from discard.");
            return;
        }
    }

    private static boolean sameDesign(Card first, Card second) {
        if (first.getDesignIndex() != null) return first.getDesignIndex().equals(second.getDesignIndex());
        return first == second || first.getId() != null && first.getId().equals(second.getId());
    }

    private static boolean retaliates(Unit unit, Side side) {
        return activeEffect(unit) == Effect.BACKLASH || activeEffect(unit) == Effect.SPARK && matchingAlly(unit, side, false, false);
    }

    private Side other(Side side) { return side == player ? rival : player; }

    private void heal(Side side, Card card, int amount) {
        int restored = Math.min(amount, rules.startingHp() - side.hp);
        if (restored <= 0 || side.hp == 0) return;
        side.hp += restored;
        event(EventType.HEAL, side, -1, -1, card, restored, card.getName() + " restores " + restored + " HP to " + side.label + ".");
    }

    private static Stats stats(Unit unit, Unit foe, Side side) {
        Card card = unit.card;
        int attack = card.getAttack() + (side.tactical ? 0 : unit.stance == Stance.STRIKE ? 100 : -150);
        int defense = card.getDefense() + (side.tactical ? 0 : unit.stance == Stance.GUARD ? 250 : -100);
        List<String> modifiers = new ArrayList<>();
        int power = card.getEffectStrength(), atk = 0, def = 0;
        if (unit.weaken > 0) { attack -= unit.weaken; defense -= unit.weaken; modifiers.add(card.getName() + " - Weakened " + unit.weaken + " ATK/DEF"); }
        if (unit.silenced) modifiers.add(card.getName() + " - monster effect sealed until next clash");
        if (unit.fortify > 0) { defense += unit.fortify; modifiers.add("Fortify: +" + unit.fortify + " DEF"); }
        if (unit.stance == Stance.GUARD && element(unit,"ironwood") && Arrays.stream(side.support).anyMatch(c -> c != null && c.getTactic() == ArenaTactic.VERDANT_BULWARK)) {
            defense += ArenaTactic.VERDANT_BULWARK.getPower(); modifiers.add("Verdant Bulwark: +" + ArenaTactic.VERDANT_BULWARK.getPower() + " DEF");
        }
        if (unit.rally > 0) { attack += unit.rally; modifiers.add(card.getName() + " · Rally +" + unit.rally + " ATK"); }
        switch (activeEffect(unit)) {
            case OVERHEAT -> { if (unit.stance == Stance.STRIKE) { atk = power; def = -200; } }
            case PURSUIT -> { if (side.lastOutcome > 0) atk = power; }
            case VENGEANCE -> { if (side.lastOutcome < 0) atk = power; }
            case WARD -> { if (unit.stance == Stance.GUARD) def = power; }
            case ROOT -> { if (matchingAlly(unit, side, false, false)) def = power; }
            case KINSHIP -> { if (matchingAlly(unit, side, true, false)) def = power; }
            case BOND -> { if (matchingAlly(unit, side, false, false)) atk = power; }
            case HUNTER -> { if (foe != null && foe.card.getRank() >= card.getRank() + 2) atk = power; }
            case BASTION -> { if (unit.stance == Stance.GUARD && matchingAlly(unit, side, false, true)) def = power; }
            case AMBUSH -> { if (prepared(side)) atk = power; }
            case MEDITATE -> { if (unit.stance == Stance.GUARD && prepared(side)) def = power; }
            case VANGUARD -> { if (Arrays.stream(side.field).anyMatch(ally -> ally != unit && element(ally,card.getElementFamilyKey()) && ally.stance == Stance.STRIKE)) atk = power; }
            case HARMONY -> { if (Arrays.stream(side.field).anyMatch(ally -> ally != unit && element(ally,card.getElementFamilyKey()) && ally.stance != unit.stance)) { if(unit.stance == Stance.STRIKE) atk = power; else def = power; } }
            case UNDERTOW -> { if (foe != null && foe.stance == Stance.STRIKE) def = power; }
            case FLOW -> {
                if (foe != null && foe.stance == Stance.STRIKE) def = power;
                if (foe != null && foe.stance == Stance.GUARD) atk = power;
            }
            case MOMENTUM -> { if (unit.repositioned) atk = power; }
            case RIPTIDE -> { if (foe != null && foe.repositioned) atk = power; }
            case GRAVEHUNTER -> { if (side.fallen.stream().anyMatch(c -> !c.isSupport() && c.getElementFamilyKey().equals(card.getElementFamilyKey()) && !sameDesign(c, card))) atk = power; }
            case EFFECT_HUNTER -> { if (foe != null && foe.card.isEffectMonster()) atk = power; }
            case PUNISH -> { if (foe != null && foe.weaken > 0) atk = power; }
            case TIDAL_GUARD -> { if (unit.stance == Stance.GUARD && Arrays.stream(side.field).anyMatch(ally -> ally != unit && ally != null && ally.repositioned && element(ally, card.getElementFamilyKey()))) def = power; }
            default -> { }
        }
        if (atk != 0 || def != 0) modifiers.add(card.getName() + " · " + card.getEffect().name() + " " + change(atk, def));
        attack += atk;
        defense += def;
        if (foe != null) {
            if (activeEffect(foe) == Effect.CURSE && card.getRank() >= foe.card.getRank()) {
                attack -= foe.card.getEffectStrength();
                modifiers.add(foe.card.getName() + " · Curse -" + foe.card.getEffectStrength() + " ATK to " + card.getName());
            }
            if (activeEffect(foe) == Effect.EXPOSE && unit.stance == Stance.GUARD) {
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
    private void rivalUpgrade() {
        if (rules.tacticalDuel()) return; // Tribute summons replace occupied zones directly.
        if (difficulty == ArenaDifficulty.EASY || emptyZone(rival) >= 0 || rival.energy < 2) return;
        var candidates = deploymentChoices(rival.energy - 1, -1);
        var best = candidates.stream().max(Comparator.comparingDouble(this::deploymentScore)).orElse(null);
        if (best == null) return;
        Card replacement = rival.hand.get(best.handIndex);
        int lane = -1;
        double weakest = Double.POSITIVE_INFINITY;
        for (int i = 0; i < rival.field.length; i++) {
            Unit unit = rival.field[i];
            if (!unit.ready) continue;
            double value = singleDeploymentScore(unit.card, unit.stance);
            if (value < weakest) { weakest = value; lane = i; }
        }
        if (lane >= 0 && singleDeploymentScore(replacement, best.stance) > weakest + 500) {
            retreat(rival, lane);
            deploy(rival, lane, best.handIndex, best.stance);
        }
    }

    private void rivalDeploy() {
        while (outcome == ArenaOutcome.ACTIVE) {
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
            Card selected = rival.hand.get(chosen.handIndex);
            var zones = summonZones(rival, selected);
            if (zones.isEmpty()) return;
            int chosenZone = zones.getFirst();
            if (rules.tacticalDuel() && selected.getTributeCount() > 0) {
                chosenZone = zones.stream().min(Comparator.comparingInt(i -> {
                    int mask = bestTributes(rival, i, selected.getTributeCount());
                    int cost = 0;
                    for (int j = 0; j < rival.field.length; j++) if ((mask & (1 << j)) != 0)
                        cost += Math.max(rival.field[j].card.getAttack(), rival.field[j].card.getDefense());
                    return cost;
                })).orElse(chosenZone);
            }
            deploy(rival, chosenZone, chosen.handIndex, chosen.stance);
        }
    }

    private List<Deployment> deploymentChoices(int energy, int exclude) {
        List<Deployment> choices = new ArrayList<>();
        for (int i = 0; i < rival.hand.size(); i++) {
            Card card = rival.hand.get(i);
            if (i == exclude || card.isSupport() || (rules.tacticalDuel() ? summonZones(rival, card).isEmpty() : energyCost(card) > energy || emptyZone(rival) < 0)) continue;
            for (Stance stance : Stance.values()) choices.add(new Deployment(i, stance));
        }
        return choices;
    }

    private double deploymentScore(Deployment option) {
        Card card = rival.hand.get(option.handIndex);
        double score = singleDeploymentScore(card, option.stance);
        if (!rules.tacticalDuel() && difficulty == ArenaDifficulty.EXPERT && occupied(rival) + 1 < rules.lanes()) {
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
            : card.getDefense() * .9 + card.getAttack() * .1) - (rules.tacticalDuel() ? card.getTributeCount() * 300 : energyCost(card) * 100);
        if (rules.tacticalDuel()) {
            if (specialSummon(rival, card)) score += 500;
            if (card.getTributeCount() > 0) {
                var values = Arrays.stream(rival.field).filter(Objects::nonNull).mapToInt(u -> Math.max(u.card.getAttack(), u.card.getDefense())).sorted().limit(card.getTributeCount()).toArray();
                score -= Arrays.stream(values).sum() * .25;
            }
            if (card.getEffect() == Effect.RECRUIT && stance == Stance.GUARD) score += 200;
            if (card.getEffect() == Effect.PURGE && prepared(player)) score += 400;
        }
        if (stance == Stance.GUARD && strongest > card.getAttack() + 100) score += 350;
        if (stance == Stance.STRIKE && occupied(player) == 0) score += 160;
        if (difficulty.ordinal() >= ArenaDifficulty.HARD.ordinal()) {
            Unit candidate = new Unit(card, stance);
            score += (stats(candidate, null, rival).attack - card.getAttack() + stats(candidate, null, rival).defense - card.getDefense()) * .55;
            switch (card.getEffect()) {
                case RALLY, BACKLASH, SPARK, RECLAIM, SALVAGE -> score += 170;
                case CHANNEL, SEARCH, RELAY -> { if (!rival.channelUsed && matchingAlly(candidate, rival, false, false) && !rival.deck.isEmpty()) score += 450; }
                case REFUND -> { if (!rival.refundUsed && matchingAlly(candidate, rival, false, false)) score += 350; }
                case RECALL -> { if (!rival.recallUsed && (rules.tacticalDuel() ? rival.hp > 400 : rival.energy > energyCost(card)) && matchingAlly(candidate, rival, false, false)
                    && player.hand.size() < rules.handLimit() && Arrays.stream(player.field).anyMatch(u -> u != null && u.card.getRank() <= card.getEffectStrength())) score += 650; }
                case PIERCE, EXPOSE, BREACH -> { if (Arrays.stream(player.field).anyMatch(u -> u != null && u.stance == Stance.GUARD)) score += 220; }
                case HUNTER -> { if (Arrays.stream(player.field).anyMatch(u -> u != null && u.card.getRank() >= card.getRank() + 2)) score += 300; }
                default -> {}
            }
            score += rival.rallies.getOrDefault(card.getElementFamilyKey(), 0) * .6;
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
            boolean originalRepositioned = unit.repositioned;
            if (original == Stance.GUARD) unit.repositioned = true;
            unit.stance = Stance.STRIKE;
            int source = lane;
            double best = possibleTargets(player).stream().mapToDouble(target -> attackScore(preview(rival, player, source, target))).max().orElse(-1000);
            unit.stance = original;
            unit.repositioned = originalRepositioned;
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
        if (option.damageToDefender() >= player.hp && option.damageToAttacker() >= rival.hp) return 0;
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
            if (option.targetFalls() && Set.of(Effect.RALLY, Effect.RECLAIM, Effect.SALVAGE).contains(player.field[option.target()].card.getEffect())) score -= 160;
            if (option.sourceFalls() && Set.of(Effect.RALLY, Effect.RECLAIM, Effect.SALVAGE).contains(rival.field[option.lane()].card.getEffect())) score += 170;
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
        var summons = java.util.stream.IntStream.range(0, player.hand.size()).mapToObj(i -> {
            Card card = player.hand.get(i);
            boolean special = specialSummon(player, card);
            List<Integer> zones = phase == Phase.DEPLOYMENT ? summonZones(player, card) : List.of();
            return new SummonView(i, !zones.isEmpty(), special ? 0 : card.getTributeCount(), special, zones,
                special ? "Special summon" : card.getSummonLabel());
        }).toList();
        boolean canDeploy = summons.stream().anyMatch(SummonView::playable);
        List<AttackPreview> previews = (phase == Phase.DEPLOYMENT || phase == Phase.BATTLE) ? attackOptions(player, rival) : List.of();
        return new View(matchId, revision, deckName, rivalName, difficulty, phase, round, rules.startingHp(),
            player.hp, rival.hp, player.energy, player.capacity, rival.energy, rival.capacity, rules.maxEnergy(),
            player.deck.size(), rival.deck.size(), rival.hand.size(), player.fallen.size(), rival.fallen.size(),
            List.copyOf(player.hand), player.hand.stream().map(ArenaMatch::energyCost).toList(), List.copyOf(lanes),
            canDeploy, outcome, reason, List.copyOf(log), List.copyOf(events), List.copyOf(previews), deployments, attacks,
            java.util.stream.IntStream.range(0, player.hand.size()).filter(i -> player.hand.get(i).isSupport())
                .mapToObj(i -> new TacticView(i, player.hand.get(i), phase == Phase.DEPLOYMENT && canPlayTactic(player, player.hand.get(i)), tacticTargets(player, player.hand.get(i).getTactic()), tacticChoiceViews(player, player.hand.get(i).getTactic()))).toList(),
            supportView(player, false), supportView(rival, true), outcome == ArenaOutcome.ACTIVE && !undo.isEmpty(),
            !rules.tacticalDuel() && phase == Phase.DEPLOYMENT && player.energy >= 1 && !player.retreatUsed, canRedraw(), canCycle(player),
            summons, !player.normalUsed, !rival.normalUsed, !player.specialUsed,
            java.util.stream.IntStream.range(0, player.field.length)
                .filter(i -> player.field[i] != null && player.field[i].card.getEffect().isActivated())
                .mapToObj(i -> new AbilityView(i, player.field[i].card,
                    phase == Phase.DEPLOYMENT && outcome == ArenaOutcome.ACTIVE ? abilityTargets(player, i) : List.of(),
                    player.field[i].card.getEffect().getActivationCost())).toList());
    }

    private List<SupportView> supportView(Side side, boolean hideTraps) {
        List<SupportView> slots = new ArrayList<>();
        for (int i = 0; i < SUPPORT_SLOTS; i++) {
            Card card = side.support[i];
            boolean hidden = hideTraps && card != null && card.getTactic().getKind() == ArenaTactic.Kind.TRAP;
            slots.add(new SupportView(i, hidden ? null : card, hidden, !hidden && side.trapArmed[i]));
        }
        return List.copyOf(slots);
    }

    // Only reversible placements are snapshotted; draws, damage and resolved attacks cannot be rewound.
    private final class UndoState {
        final List<Card> hand = List.copyOf(player.hand);
        final Unit[] field = Arrays.stream(player.field).map(u -> u == null ? null : new Unit(u)).toArray(Unit[]::new);
        final Card[] support = player.support.clone();
        final boolean[] armed = player.trapArmed.clone();
        final int energy = player.energy, deployed = deployments;
        final Map<String,Integer> rallies = Map.copyOf(player.rallies);
        final List<Card> fallen = List.copyOf(player.fallen);
        final boolean refundUsed = player.refundUsed, retreatUsed = player.retreatUsed;
        final boolean normalUsed = player.normalUsed, specialUsed = player.specialUsed;
        final boolean wellspringUsed = player.wellspringUsed, lockdownUsed = player.lockdownUsed;
        final String specialElement = player.specialElement;
        final Set<ArenaTactic> magicUsed = Set.copyOf(player.magicUsed);
        final List<String> messages = List.copyOf(log);
        void restore() {
            player.hand.clear(); player.hand.addAll(hand);
            System.arraycopy(field, 0, player.field, 0, field.length);
            System.arraycopy(support, 0, player.support, 0, support.length);
            System.arraycopy(armed, 0, player.trapArmed, 0, armed.length);
            player.energy = energy; deployments = deployed;
            player.rallies.clear(); player.rallies.putAll(rallies);
            player.refundUsed = refundUsed; player.retreatUsed = retreatUsed;
            player.normalUsed = normalUsed; player.specialUsed = specialUsed; player.specialElement = specialElement;
            player.wellspringUsed = wellspringUsed; player.lockdownUsed = lockdownUsed;
            player.magicUsed.clear(); player.magicUsed.addAll(magicUsed);
            player.fallen.clear(); player.fallen.addAll(fallen);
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
        int hp = rules.startingHp(), turns, capacity, energy, fatigue, lastOutcome, recoveryRound;
        boolean channelUsed, insightUsed, refundUsed, recallUsed, retreatUsed, cycleUsed, breachUsed;
        final boolean tactical = rules.tacticalDuel();
        boolean normalUsed, specialUsed, wellspringUsed, lockdownUsed;
        String specialElement = "";
        final Set<ArenaTactic> magicUsed = EnumSet.noneOf(ArenaTactic.class);
        final Set<Effect> activatedEffects = EnumSet.noneOf(Effect.class);
        final Map<String,Integer> rallies = new HashMap<>();
        final Card[] support = new Card[SUPPORT_SLOTS];
        final boolean[] trapArmed = new boolean[SUPPORT_SLOTS];
        Side(String key, String label, List<Card> cards) {
            this.key = key; this.label = label;
            var shuffled = new ArrayList<>(cards);
            Collections.shuffle(shuffled, random);
            deck = new ArrayDeque<>(shuffled);
        }
    }

    private static final class Unit {
        final Card card;
        Stance stance;
        boolean ready, switched, silenced, repositioned;
        int rally, weaken, fortify;
        Unit(Unit source) {
            card = source.card; stance = source.stance;
            ready = source.ready; switched = source.switched; rally = source.rally; weaken = source.weaken; silenced = source.silenced;
            fortify = source.fortify;
            repositioned = source.repositioned;
        }
        Unit(Card card, Stance stance) {
            this.card = card; this.stance = stance;
        }
    }

    private record Stats(int attack, int defense, List<String> modifiers) {}
    private static Effect activeEffect(Unit unit) { return unit == null || unit.silenced ? Effect.NONE : unit.card.getEffect(); }
    private record Deployment(int handIndex, Stance stance) {}
    public record UnitView(Card card, Stance stance, boolean ready, boolean switched, int attack, int defense, List<String> modifiers) {}
    public record LaneView(int index, UnitView player, UnitView rival) {}
    public record AttackPreview(int lane, int target, String attacker, String defender, int attack, int opposing, String opposingStat,
                                boolean sourceFalls, boolean targetFalls, int damageToDefender, int damageToAttacker, String result, List<String> modifiers, ArenaTactic triggeredTrap) {}
    public record TacticView(int index, Card card, boolean playable, List<Integer> targets, List<AbilityTarget> choices) {}
    public record AbilityTarget(int value, String label) {}
    public record AbilityView(int lane, Card card, List<AbilityTarget> targets, int cost) {
        public boolean isPlayable() { return !targets.isEmpty(); }
    }
    public record SummonView(int index, boolean playable, int tributes, boolean special, List<Integer> zones, String label) {}
    public record SupportView(int index, Card card, boolean hidden, boolean armed) {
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
                       List<SupportView> playerSupport, List<SupportView> rivalSupport, boolean canUndo, boolean canRetreat, boolean canRedraw, boolean canCycle,
                       List<SummonView> summons, boolean normalAvailable, boolean rivalNormalAvailable, boolean specialAvailable,
                       List<AbilityView> abilities) {
        public boolean isActive() { return outcome == ArenaOutcome.ACTIVE; }
        public boolean isDeployPhase() { return phase == Phase.DEPLOYMENT; }
        public boolean isRivalFieldEmpty() { return lanes.stream().noneMatch(lane -> lane.rival() != null); }
    }
}
