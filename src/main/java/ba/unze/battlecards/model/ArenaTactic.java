package ba.unze.battlecards.model;

/** Stable catalogue identities for the original support cards. */
public enum ArenaTactic {
    WAR_CHANT(Kind.MAGIC, "War Chant", 1, "Your next attack gains 350 ATK.", "Ember", Rarity.COMMON, 76),
    MENDING_SIGIL(Kind.MAGIC, "Mending Sigil", 2, "Restore up to 700 core HP.", "Tide", Rarity.COMMON, 77),
    TIDAL_INSIGHT(Kind.MAGIC, "Tidal Insight", 1, "Draw up to two cards, without exceeding the hand limit.", "Tide", Rarity.RARE, 78),
    EMBER_PULSE(Kind.MAGIC, "Ember Pulse", 2, "Deal 450 damage to the opposing core.", "Ember", Rarity.SUPER_RARE, 79),
    AEGIS_SEAL(Kind.TRAP, "Aegis Seal", 1, "Absorb up to 600 damage from the next attack that damages your core.", "Hollow", Rarity.COMMON, 80),
    SNARE_RUNE(Kind.TRAP, "Snare Rune", 1, "Reduce the next incoming attack by 400 ATK.", "Hollow", Rarity.RARE, 81),
    MIRROR_WARD(Kind.TRAP, "Mirror Ward", 2, "Absorb up to 950 damage from the next direct attack.", "Hollow", Rarity.SUPER_RARE, 82),
    THORN_REBUKE(Kind.TRAP, "Thorn Rebuke", 1, "Deal 350 damage to the attacking core when an enemy attacks.", "Ironwood", Rarity.RARE, 83);

    public enum Kind { MAGIC, TRAP }
    private final Kind kind;
    private final String label;
    private final int cost;
    private final String description, element;
    private final Rarity rarity;
    private final int artIndex;

    ArenaTactic(Kind kind, String label, int cost, String description, String element, Rarity rarity, int artIndex) {
        this.kind = kind; this.label = label; this.cost = cost; this.description = description;
        this.element = element; this.rarity = rarity; this.artIndex = artIndex;
    }
    public Kind getKind() { return kind; }
    public String getLabel() { return label; }
    public int getCost() { return cost; }
    public String getDescription() { return description; }
    public String getElement() { return element; }
    public Rarity getRarity() { return rarity; }
    public int getArtIndex() { return artIndex; }
}
