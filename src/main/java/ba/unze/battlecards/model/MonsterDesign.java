package ba.unze.battlecards.model;

import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

public record MonsterDesign(int artIndex, String name, Type type, String role, int level, int attack,
                            int defense, Effect effect, int strength) {
    public enum Type {
        DRAGON("Dragon"), BEAST("Beast"), WARRIOR("Warrior"), SPELLCASTER("Spellcaster"),
        SPIRIT("Spirit"), FIEND("Fiend"), CONSTRUCT("Construct"), MACHINE("Machine"),
        AQUATIC("Aquatic"), INSECT("Insect"), PLANT("Plant"), REPTILE("Reptile"),
        UNDEAD("Undead"), CELESTIAL("Celestial");

        private final String label;
        Type(String label) { this.label = label; }
        public String getLabel() { return label; }
    }

    public enum Effect {
        NONE("", ""),
        OVERHEAT("While this monster is in Attack Position, it gains %d ATK and loses 200 DEF. Each resolved attack by this monster also inflicts 200 damage to its controller.",
            "Attack Position: +%d ATK, -200 DEF. Attacking deals 200 damage to you."),
        PURSUIT("While your most recent resolved battle was a win, this monster gains %d ATK. The bonus ends when your battle result changes.", "Most recent battle won: +%d ATK."),
        RALLY("If this monster is destroyed: the next monster of the same element you Summon gains %d ATK until its next resolved battle. Only the highest pending bonus per element applies.",
            "If destroyed: next matching Summon gains %d ATK for its next battle."),
        WARD("While this monster is in Defense Position, it gains %d DEF.", "Defense Position: +%d DEF."),
        ROOT("While you control another monster of the same element, this monster gains %d DEF.",
            "Control another matching element: +%d DEF."),
        KINSHIP("While you control another monster of the same creature type, this monster gains %d DEF.",
            "Control another matching type: +%d DEF."),
        CURSE("During battle with an opposing monster whose Level is equal to or greater than this monster's Level, that opposing monster loses %d ATK for that battle.",
            "Battle against equal/higher Level: opposing monster -%d ATK."),
        EXPOSE("During battle with a Defense Position monster, that monster loses %d DEF for that battle.", "Opposing Defense monster loses %d DEF during battle."),
        UNDERTOW("During battle with an Attack Position monster, this monster gains %d DEF for that battle.", "Vs Attack Position: +%d DEF during battle."),
        FLOW("During battle, this monster gains %1$d DEF against an Attack Position monster, or %1$d ATK against a Defense Position monster, for that battle.",
            "+%1$d DEF vs Attack, or +%1$d ATK vs Defense during battle."),
        VENGEANCE("While your most recent resolved battle was a loss, this monster gains %d ATK. The bonus ends when your battle result changes.", "Most recent battle lost: +%d ATK."),
        BOND("While you control another monster of the same element, this monster gains %d ATK.", "Control another matching element: +%d ATK."),
        BASTION("While this monster and another monster you control of the same element are both in Defense Position, this monster gains %d DEF.", "Matching Defense ally: +%d DEF in Defense."),
        CHANNEL("When this monster is Summoned from hand while you control another monster of the same element: draw %d card if your Deck and hand permit. Uses your shared bonus-draw allowance (once per turn).", "Summon with matching ally: draw %d (shared draw limit)."),
        SEARCH("When this monster is Summoned from hand while you control another monster of the same element: automatically add the first Level %d or lower monster of this element from your Deck to your hand, if available. Uses your shared bonus-draw allowance (once per turn).", "Summon with matching ally: search matching Level %d or lower (shared draw limit)."),
        SALVAGE("If this monster is destroyed: add the most recently discarded Spell or Trap to your hand (max %d), if one exists and hand space permits. Uses your shared recovery allowance (once per round).", "If destroyed: recover %d Spell/Trap (shared recovery limit)."),
        REFUND("When this monster is Summoned from hand while you control another monster of the same element: unlock %d Special Summon of a Level 3 or lower monster of this element from your hand this turn. Uses the shared Special Summon allowance.", "Summon with matching ally: unlock %d matching Level 3 or lower Special Summon."),
        RECLAIM("If this monster is destroyed: add the most recently discarded other monster of the same element, Level %d or lower, to your hand if available. Uses your shared recovery allowance (once per round).", "If destroyed: recover different matching Level %d or lower (shared recovery)."),
        BACKLASH("If this monster is destroyed by battle: inflict %d damage to your opponent.", "Destroyed by battle: inflict %d damage."),
        PIERCE("If this monster attacks a Defense Position monster, inflict piercing battle damage equal to the excess of its ATK over that monster's DEF, up to %d. Only the highest piercing limit applies.", "Attack Defense: inflict up to %d piercing damage."),
        DRAIN("If this monster attacks and destroys an opposing monster by battle without being destroyed itself: recover up to %d HP.", "Destroy a monster in battle while attacking and survive: heal %d HP."),
        AMBUSH("While you control at least one card in your Spell/Trap Zone, this monster gains %d ATK.", "Control Spell/Trap: +%d ATK."),
        RECALL("When this monster is Summoned from hand while you control another monster of the same element: automatically pay 400 HP if possible; return the highest-Level eligible opposing monster of Level %d or lower to its owner's hand. The hand must have space and Anchor protection prevents return. Once per turn shared with Mist Gate.", "Summon with matching ally: pay 400 HP; return opposing Level %d or lower."),
        MEDITATE("While this monster is in Defense Position and you control a card in your Spell/Trap Zone, it gains %d DEF.", "Defense with Spell/Trap: +%d DEF."),
        VANGUARD("While you control another Attack Position monster of the same element, this monster gains %d ATK.", "Matching Attack ally: +%d ATK."),
        HARMONY("While you control another monster of the same element in the opposite position, this monster gains %1$d ATK in Attack Position or %1$d DEF in Defense Position.", "Matching opposite-position ally: +%1$d ATK or DEF."),
        ANCHOR("While this monster is in Defense Position and you control another monster of the same element, opposing return-to-hand effects cannot select it.", "Matching ally + Defense: resist return to hand."),
        BREACH("If this monster attacks and destroys an opposing monster by battle without being destroyed, and you control another monster of the same element: destroy the first occupied opposing Spell/Trap Zone (max %d per turn, shared with Purge).", "Win attack with matching ally: destroy %d opposing support."),
        RELAY("When this monster is Summoned from hand while you control another monster of the same element: automatically add the first Spell or Trap from your Deck to your hand (max %d). Uses the shared bonus-draw allowance (once per turn).", "Summon with matching ally: search %d Spell/Trap (shared draw limit)."),
        HUNTER("During battle with a monster whose Level is at least 2 higher than this monster's Level, this monster gains %d ATK for that battle.", "Battle against 2+ higher Levels: +%d ATK."),
        FAMILIAR("If you control a monster of the same element: you can Special Summon this Level 3 or lower monster from your hand without Tribute (%d per turn, shared Special Summon allowance).", "Matching ally: Special Summon from hand (%d per turn, shared)."),
        RECRUIT("If this monster is destroyed by battle: automatically Special Summon a different Level %d or lower monster of its element from your Deck to its vacated zone in Defense Position, if available. Uses both your shared recovery and Special Summon allowances.", "Destroyed by battle: recruit matching Level %d or lower in Defense."),
        PURGE("When this monster is Tribute Summoned, or Summoned from hand while you control another monster of the same element: destroy the first occupied opposing Spell/Trap Zone (max %d per turn, shared with Breach).", "Tribute/ally Summon: destroy %d opposing support."),
        WELLSPRING("When this monster is Summoned from hand while you control another monster of the same element: recover up to %d HP. Once per turn across your monsters with this effect.", "Summon with matching ally: recover %d HP (once per turn)."),
        LOCKDOWN("When Tribute Summoned, or when Summoned while you control another monster of the same element: change the strongest eligible opposing monster to Defense Position; it loses %d ATK and DEF until its next resolved battle. Once per turn across your monsters with this effect.", "Tribute/ally: strongest foe to Defense, -%d ATK/DEF."),
        FORTIFY("During your Deployment Phase, if this monster is ready: pay 250 HP and target another Defense Position monster you control; it gains %d DEF until its next resolved battle. This monster cannot attack or change position this turn. Once per turn across your monsters with this effect.", "Pay 250 HP: another Defense monster +%d DEF for its next battle. Exhaust this monster."),
        SCOUR("During your Deployment Phase, if this monster is ready and you control another monster of the same element: pay 350 HP and target an opposing Spell/Trap Zone containing a card; destroy that card (up to %d). This monster cannot attack or change position this turn. Once per turn across your monsters with this effect.", "With matching ally, pay 350 HP: destroy %d opposing support. Exhaust this monster."),
        PIN("During your Deployment Phase, if this monster is ready: pay 300 HP and target an opposing Attack Position monster of Level %d or lower; change it to Defense Position. This monster cannot attack or change position this turn. Once per turn across your monsters with this effect.", "Pay 300 HP: change an opposing Level %d or lower monster to Defense. Exhaust this monster."),
        HEX("During your Deployment Phase, if this monster is ready: pay 300 HP and target an opposing Effect Monster of Level %d or lower; negate its monster effect until its next resolved battle ends. This monster cannot attack or change position this turn. Once per turn across your monsters with this effect.", "Pay 300 HP: negate a Level %d or lower monster effect until its next battle. Exhaust this monster."),
        FOCUS("During your Deployment Phase, if this monster is ready and you control another monster of the same element: pay 400 HP; draw %d card. This monster cannot attack or change position this turn. Uses your shared bonus-draw allowance (once per turn).", "With matching ally, pay 400 HP: draw %d. Exhaust this monster. Shared draw limit."),
        OFFERING("If this monster is used as a Tribute for a Tribute Summon: after the Summon, draw %d card if you have space in your hand and cards in your Deck. Uses your shared bonus-draw allowance (once per turn).", "If Tributed for a Summon: draw %d (shared bonus-draw limit)."),
        SPARK("If this monster is destroyed by battle while you control another monster of the same element: inflict %d damage to your opponent.", "Destroyed by battle with matching ally: inflict %d damage."),
        MOMENTUM("If this monster has changed battle position since its last resolved battle: it gains %d ATK during its next resolved battle. Does not stack.", "Position changed: +%d ATK for next battle."),
        RIPTIDE("During battle against a monster that changed battle position since its last resolved battle: this monster gains %d ATK for that battle.", "Battle against repositioned monster: +%d ATK."),
        GRAVEHUNTER("While your Graveyard contains a different monster of the same element: this monster gains %d ATK.", "Different matching monster in Graveyard: +%d ATK."),
        EFFECT_HUNTER("During battle against an opposing Effect Monster: this monster gains %d ATK for that battle.", "Battle against Effect Monster: +%d ATK."),
        PUNISH("During battle against a monster affected by an unresolved temporary ATK/DEF reduction: this monster gains %d ATK for that battle.", "Battle against weakened monster: +%d ATK."),
        TIDAL_GUARD("While this monster is in Defense Position and another monster of the same element has changed position since its last resolved battle: this monster gains %d DEF. Does not stack.", "Defense with repositioned matching ally: +%d DEF."),
        TRIBUTE_RALLY("When this monster is Tribute Summoned while you control another monster of the same element: it gains %d ATK until its next resolved battle. Only the highest Rally bonus applies.", "Tribute Summon with matching ally: +%d ATK for next battle.");

        private final String rule;
        private final String compactRule;
        Effect(String rule, String compactRule) {
            this.rule = rule;
            this.compactRule = compactRule;
        }
        public String describe(int strength) { return rule.formatted(strength); }
        public String describeCompact(int strength) { return compactRule.formatted(strength); }
        public boolean isActivated() {
            return switch (this) {
                case FORTIFY, SCOUR, PIN, HEX, FOCUS -> true;
                default -> false;
            };
        }
        public int getActivationCost() {
            return switch (this) {
                case FORTIFY -> 250;
                case SCOUR -> 350;
                case PIN, HEX -> 300;
                case FOCUS -> 400;
                default -> 0;
            };
        }
        public String getTimingLabel() {
            return switch (this) {
                case NONE -> "Normal Monster";
                case FORTIFY, SCOUR, PIN, HEX, FOCUS -> "Ignition Effect";
                case FAMILIAR -> "Summoning Effect";
                case CHANNEL, SEARCH, REFUND, WELLSPRING, LOCKDOWN, PURGE, RECALL, RELAY,
                     RALLY, SALVAGE, RECLAIM, BACKLASH, RECRUIT, OFFERING, DRAIN, BREACH, SPARK, TRIBUTE_RALLY -> "Trigger Effect";
                case HUNTER, CURSE, EXPOSE, UNDERTOW, FLOW, PIERCE, MOMENTUM, RIPTIDE, EFFECT_HUNTER, PUNISH -> "Battle Effect";
                default -> "Continuous Effect";
            };
        }
    }

    private static final List<MonsterDesign> INVENTORY = load("monster-balance.txt", 0, Card.LAST_ART_INDEX);
    private static final List<MonsterDesign> LEGACY = load("monster-balance-v2.txt", 0, Card.LAST_ART_INDEX);
    private static final List<MonsterDesign> ARENA_V3 = load("monster-balance-v3.txt", 0, Card.LAST_ART_INDEX);
    private static final List<MonsterDesign> MAJOR_EXPANSION = load("major-expansion-balance.txt", Card.FIRST_MAJOR_EXPANSION_ART_INDEX, Card.LAST_MAJOR_EXPANSION_ART_INDEX);
    private static final Map<Integer, MonsterDesign> BY_ART = java.util.stream.Stream.concat(INVENTORY.stream(), MAJOR_EXPANSION.stream())
        .collect(Collectors.toUnmodifiableMap(MonsterDesign::artIndex, Function.identity()));

    public static List<MonsterDesign> inventory() { return INVENTORY; }
    public static List<MonsterDesign> majorExpansionInventory() { return MAJOR_EXPANSION; }
    public static List<MonsterDesign> legacyInventory() { return LEGACY; }
    public static List<MonsterDesign> arenaV3Inventory() { return ARENA_V3; }

    public static MonsterDesign legacyOf(Card card) {
        Integer index = card.getDesignIndex();
        if (index == null) return null;
        if (index >= 0 && index < LEGACY.size()) return LEGACY.get(index);
        MonsterDesign design = BY_ART.get(index);
        if (design == null) return null;
        return switch (design.effect) {
            case OVERHEAT, PURSUIT, WARD, ROOT, KINSHIP, CURSE, EXPOSE, UNDERTOW, FLOW, VENGEANCE, RALLY -> design;
            default -> null;
        };
    }

    public String legacyEffectText() {
        return switch (effect) {
            case OVERHEAT -> "In Strike, gain %d ATK and lose 200 DEF.".formatted(strength);
            case ROOT -> "If the previous monster shares this element, gain %d DEF.".formatted(strength);
            case KINSHIP -> "If the previous monster shares this creature type, gain %d DEF.".formatted(strength);
            case RALLY -> "After a loss, the next matching monster gains %d ATK.".formatted(strength);
            case FLOW -> "Gain %1$d DEF vs Strike or %1$d ATK vs Guard.".formatted(strength);
            default -> effect.describeCompact(strength);
        };
    }

    public static MonsterDesign of(Card card) {
        return card.getDesignIndex() == null ? null : BY_ART.get(card.getDesignIndex());
    }

    private static List<MonsterDesign> load(String resource, int first, int last) {
        try {
            var inventory = new ClassPathResource(resource).getContentAsString(StandardCharsets.UTF_8)
                .lines().filter(line -> !line.isBlank() && !line.startsWith("#"))
                .map(MonsterDesign::parse).toList();
            if (inventory.size() != last - first + 1
                    || java.util.stream.IntStream.range(0, inventory.size()).anyMatch(i -> inventory.get(i).artIndex() != first + i)) {
                throw new IllegalStateException("Monster balance does not cover the complete BattleCards inventory.");
            }
            return inventory;
        } catch (IOException ex) {
            throw new IllegalStateException("Unable to load monster balance.", ex);
        }
    }

    private static MonsterDesign parse(String line) {
        String[] fields = line.split("\\|");
        int artIndex = Integer.parseInt(fields[0]);
        int level = Integer.parseInt(fields[3]);
        int attack = Integer.parseInt(fields[4]);
        int defense = Integer.parseInt(fields[5]);
        Effect effect = Effect.valueOf(fields[6]);
        int strength = Integer.parseInt(fields[7]);
        CardDesign card = CardDesign.of(artIndex);
        if (card == null || level < 1 || level > 8 || attack < 0 || defense < 0
            || attack > 3500 || defense > 3500 || strength < 0 || strength > 700
            || (strength == 0) != (effect == Effect.NONE)) {
            throw new IllegalStateException("Invalid monster balance row: " + line);
        }
        return new MonsterDesign(artIndex, card.name(), Type.valueOf(fields[1]), fields[2], level,
            attack, defense, effect, strength);
    }
}
