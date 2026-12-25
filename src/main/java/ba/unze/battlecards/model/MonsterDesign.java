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
        OVERHEAT("In Strike, gain %d ATK and lose 200 DEF this round.",
            "In Strike, gain %d ATK and lose 200 DEF."),
        PURSUIT("If your previous monster won, gain %d ATK this round.",
            "Gain %d ATK if your last ally won."),
        RALLY("On loss, your next ally of this element gains %d ATK for its round.",
            "On loss, next ally gains %d ATK if same element."),
        WARD("In Guard, gain %d DEF this round.", "Gain %d DEF in Guard."),
        ROOT("If your previous monster shared this element, gain %d DEF this round.",
            "If last ally shares this element, gain %d DEF."),
        KINSHIP("If your previous monster shared this creature type, gain %d DEF this round.",
            "If last ally shares this creature type, gain %d DEF."),
        CURSE("An opposing monster of equal or higher level loses %d ATK this round.",
            "Equal- or higher-level foes lose %d ATK."),
        EXPOSE("An opponent in Guard loses %d DEF this round.", "Foes in Guard lose %d DEF."),
        UNDERTOW("Against Strike, gain %d DEF this round.", "Gain %d DEF against Strike."),
        FLOW("Against Strike, gain %1$d DEF. Against Guard, gain %1$d ATK. Lasts this round.",
            "Gain %1$d DEF vs Strike or %1$d ATK vs Guard."),
        VENGEANCE("If your previous monster lost, gain %d ATK this round.",
            "Gain %d ATK if your last ally lost.");

        private final String rule;
        private final String compactRule;
        Effect(String rule, String compactRule) {
            this.rule = rule;
            this.compactRule = compactRule;
        }
        public String describe(int strength) { return rule.formatted(strength); }
        public String describeCompact(int strength) { return compactRule.formatted(strength); }
    }

    private static final List<MonsterDesign> INVENTORY = load();
    private static final Map<Integer, MonsterDesign> BY_ART = INVENTORY.stream()
        .collect(Collectors.toUnmodifiableMap(MonsterDesign::artIndex, Function.identity()));

    public static List<MonsterDesign> inventory() { return INVENTORY; }

    public static MonsterDesign of(Card card) {
        MonsterDesign design = BY_ART.get(card.getArtIndex());
        return design != null && design.name.equals(card.getName()) ? design : null;
    }

    private static List<MonsterDesign> load() {
        try {
            var inventory = new ClassPathResource("monster-balance.txt").getContentAsString(StandardCharsets.UTF_8)
                .lines().filter(line -> !line.isBlank() && !line.startsWith("#"))
                .map(MonsterDesign::parse).toList();
            if (inventory.size() != Card.LAST_ART_INDEX + 1) {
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
        if (card == null || level < 1 || level > 6 || attack < 0 || defense < 0
            || attack > 3500 || defense > 3500 || strength < 0 || strength > 700
            || (strength == 0) != (effect == Effect.NONE)) {
            throw new IllegalStateException("Invalid monster balance row: " + line);
        }
        return new MonsterDesign(artIndex, card.name(), Type.valueOf(fields[1]), fields[2], level,
            attack, defense, effect, strength);
    }
}
