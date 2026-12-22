package ba.unze.battlecards.model;

import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

public record CardDesign(int artIndex, String name, Family family, Rarity rarity,
                         Set<String> themes, Set<PackCover> exclusive) {
    private static final Map<Integer, CardDesign> DESIGNS = load();

    public enum Family {
        BEAST("Beast", "◆"), DRAGON("Dragon", "▲"), WARRIOR("Warrior", "✦"),
        CONSTRUCT("Construct", "⬢"), SPIRIT("Spirit", "◇");

        private final String label;
        private final String symbol;

        Family(String label, String symbol) {
            this.label = label;
            this.symbol = symbol;
        }

        public String getLabel() { return label; }
        public String getSymbol() { return symbol; }
    }

    public static CardDesign of(int artIndex) {
        return DESIGNS.get(artIndex);
    }

    public static CardDesign of(Card card) {
        CardDesign design = of(card.getArtIndex());
        return design != null && design.name.equals(card.getName()) ? design : null;
    }

    private static Map<Integer, CardDesign> load() {
        try {
            return new ClassPathResource("card-designs.txt").getContentAsString(StandardCharsets.UTF_8)
                .lines().filter(line -> !line.isBlank() && !line.startsWith("#"))
                .map(CardDesign::parse).collect(Collectors.toUnmodifiableMap(CardDesign::artIndex, Function.identity()));
        } catch (IOException e) {
            throw new IllegalStateException("Unable to load card designs.", e);
        }
    }

    private static CardDesign parse(String line) {
        String[] fields = line.split("\\|", -1);
        return new CardDesign(Integer.parseInt(fields[0]), fields[1], Family.valueOf(fields[2]),
            Rarity.valueOf(fields[3]), entries(fields[4], Function.identity()), entries(fields[5], PackCover::valueOf));
    }

    private static <T> Set<T> entries(String value, Function<String, T> mapper) {
        if (value.isEmpty()) return Set.of();
        return Arrays.stream(value.split(",")).map(mapper).collect(Collectors.toUnmodifiableSet());
    }
}
