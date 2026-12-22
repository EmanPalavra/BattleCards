package ba.unze.battlecards.model;

import java.util.Locale;

public enum Rarity {
    COMMON("Common"), RARE("Rare"), SUPER_RARE("Super Rare"), ULTRA_RARE("Ultra Rare"),
    SECRET_RARE("Secret Rare"), ULTIMATE_RARE("Ultimate Rare"), ASTRAL_RARE("Astral Rare");

    private final String label;

    Rarity(String label) {
        this.label = label;
    }

    public String getLabel() { return label; }
    public String getCssName() { return name().toLowerCase(Locale.ROOT).replace('_', '-'); }
}
