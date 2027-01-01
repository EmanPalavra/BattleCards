package ba.unze.battlecards.model;

public enum PackCover {
    EMBER("Ember Court", "ember", "Ember", "Fire, forges and volcanic beasts", 20),
    TIDE("Tide Archive", "tide", "Tide", "Tidal magic and underwater guardians", 35),
    HOLLOW("Hollow Vault", "hollow", "Hollow", "Crypt spirits and forgotten relics", 50),
    IRONWOOD("Ironwood March", "ironwood", "Ironwood", "Forest beasts and living constructs", 64),
    WRATH("Wrath of the Ancients", "wrath", "ANCIENT", "Ancient beasts, forged giants and ruins", 19),
    ASTRAL("Beyond the Astral Veil", "astral", "ASTRAL", "Celestial beasts and arcane guardians", 75),
    THRONE("Throne of the Fallen", "throne", "FALLEN", "Undead guardians, dark warriors and fallen rulers", 49);

    private final String label;
    private final String fileName;
    private final String affinity;
    private final String theme;
    private final int featuredArtIndex;

    PackCover(String label, String fileName, String affinity, String theme, int featuredArtIndex) {
        this.label = label;
        this.fileName = fileName;
        this.affinity = affinity;
        this.theme = theme;
        this.featuredArtIndex = featuredArtIndex;
    }

    public String getLabel() { return label; }
    public String getFileName() { return fileName; }
    public String getTheme() { return theme; }
    public int getFeaturedArtIndex() { return featuredArtIndex; }
    public boolean isExpansion() {
        return switch (this) {
            case WRATH, ASTRAL, THRONE -> true;
            default -> false;
        };
    }

    public int weight(Card card) {
        CardDesign design = CardDesign.of(card);
        if (card.isRetired()) return 0;
        if (card.isSupport()) return affinity.equalsIgnoreCase(card.getTactic().getElement()) ? 8 : 2;
        if (design == null) return 4;
        if (!design.exclusive().isEmpty() && !design.exclusive().contains(this)) return 0;
        if (design.artIndex() >= Card.FIRST_MAJOR_EXPANSION_ART_INDEX) {
            // Conservative individual weights protect existing chase cards; rarity odds stay unchanged.
            if (!affinity.equalsIgnoreCase(card.getElement()) && !design.themes().contains(affinity)) return 0;
            return switch (card.getRarity()) {
                case ULTIMATE_RARE, ASTRAL_RARE -> 1;
                case SECRET_RARE -> 2;
                default -> 4;
            };
        }
        if (design.artIndex() == featuredArtIndex) return 12;
        if (affinity.equalsIgnoreCase(card.getElement()) || design.themes().contains(affinity)
                || design.exclusive().contains(this)) return 8;
        if (design.themes().contains("GENERAL")) return 4;
        return card.getRarity() == Rarity.RARE ? 1 : 0;
    }
}
