package ba.unze.battlecards.model;

import jakarta.persistence.*;

import java.util.Locale;

@Entity
@Table(name = "cards")
public class Card {
    public static final int FIRST_EXPANSION_ART_INDEX = 66;
    public static final int LAST_ART_INDEX = 75;
    public static final int LAST_SUPPORT_ART_INDEX = 83;

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 80)
    private String name;
    @Column(nullable = false, length = 30)
    private String element;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Rarity rarity;
    @Column(nullable = false)
    private int attack;
    @Column(nullable = false)
    private int defense;
    @Column(nullable = false, length = 600)
    private String description;
    // Indeks slike u atlasu, redom slijeva nadesno i od vrha prema dnu.
    @Column(nullable = false)
    private int artIndex;
    // Original design identity is immutable and independent of the name and chosen artwork.
    @Column(name = "design_index", updatable = false)
    private Integer designIndex;
    private Boolean retired;
    @Enumerated(EnumType.STRING)
    @Column(name = "tactic_key", length = 30, updatable = false)
    private ArenaTactic tactic;

    protected Card() {}

    public Card(String name, String element, Rarity rarity, int attack, int defense, String description, int artIndex) {
        update(name, element, rarity, attack, defense, description, artIndex);
        CardDesign design = CardDesign.of(artIndex);
        if (design != null && design.name().equals(name)) designIndex = artIndex;
    }
    public static Card custom(String name, String element, Rarity rarity, int attack, int defense,
                              String description, int artIndex) {
        Card card = new Card();
        card.update(name, element, rarity, attack, defense, description, artIndex);
        return card;
    }
    public static Card support(ArenaTactic tactic) {
        Card card = custom(tactic.getLabel(), tactic.getElement(), tactic.getRarity(), 0, 0, tactic.getDescription(), tactic.getArtIndex());
        card.tactic = tactic;
        return card;
    }
    public ArenaTactic getTactic() { return tactic; }
    public boolean isSupport() { return tactic != null; }
    public String getCardType() { return tactic == null ? "MONSTER" : tactic.getKind().name(); }
    public String getTypeLabel() { return tactic == null ? "Monster" : tactic.getKind() == ArenaTactic.Kind.MAGIC ? "Magic" : "Trap"; }
    public void update(String name, String element, Rarity rarity, int attack, int defense, String description, int artIndex) {
        this.name = name;
        this.element = element;
        this.rarity = rarity;
        this.attack = tactic == null ? attack : 0;
        this.defense = tactic == null ? defense : 0;
        this.description = description;
        this.artIndex = tactic == null ? artIndex : tactic.getArtIndex();
    }
    public Long getId() { return id; }
    public String getName() { return name; }
    public String getElement() { return element; }
    public Rarity getRarity() { return rarity; }
    public int getAttack() { return attack; }
    public int getDefense() { return defense; }
    public String getDescription() { return description; }
    public int getArtIndex() { return artIndex; }
    public Integer getDesignIndex() { return designIndex; }
    public static String elementFamilyKey(String element) {
        String key = element.strip().toLowerCase(Locale.ROOT);
        return switch (key) {
            case "fire" -> "ember";
            case "ice", "water" -> "tide";
            case "shadow", "dark" -> "hollow";
            case "nature", "earth" -> "ironwood";
            default -> key;
        };
    }

    public String getElementFamilyKey() { return elementFamilyKey(element); }

    public String getElementFamilyLabel() {
        return elementFamilyLabel(element);
    }

    public static String elementFamilyLabel(String element) {
        return switch (elementFamilyKey(element)) {
            case "ember" -> "Ember";
            case "tide" -> "Tide";
            case "hollow" -> "Hollow";
            case "ironwood" -> "Ironwood";
            default -> element.strip();
        };
    }

    public boolean isRetired() { return Boolean.TRUE.equals(retired); }
    public void retire() { retired = true; }
    public CardDesign.Family getFamily() {
        CardDesign design = designIndex == null ? CardDesign.of(artIndex) : CardDesign.of(designIndex);
        return design == null ? CardDesign.Family.BEAST : design.family();
    }

    public String getSetCode() {
        if (isSupport()) return "ARC";
        int identity = designIndex == null ? artIndex : designIndex;
        if (identity < 6) return "OR";
        return identity < FIRST_EXPANSION_ART_INDEX ? "FE" : "FE-X";
    }

    public String getCreatureType() {
        if (isSupport()) return getTypeLabel();
        MonsterDesign design = MonsterDesign.of(this);
        return design == null ? getFamily().getLabel() : design.type().getLabel();
    }

    public MonsterDesign.Effect getEffect() {
        MonsterDesign design = MonsterDesign.of(this);
        return design == null ? MonsterDesign.Effect.NONE : design.effect();
    }

    public int getEffectStrength() {
        MonsterDesign design = MonsterDesign.of(this);
        return design == null ? 0 : design.strength();
    }

    public String getEffectText() {
        if (isSupport()) return tactic.getDescription();
        MonsterDesign.Effect effect = getEffect();
        String family = getElementFamilyKey();
        return !isRetired() && ("ember".equals(family) || "tide".equals(family))
            ? effect.describeCompact(getEffectStrength()) : effect.describe(getEffectStrength());
    }
    public boolean isEffectMonster() { return getEffect() != MonsterDesign.Effect.NONE; }

    public String getCombatRole() {
        if (isSupport()) return "Support";
        MonsterDesign design = MonsterDesign.of(this);
        return design == null ? "Fighter" : design.role();
    }

    public int getRank() {
        if (isSupport()) return 0;
        MonsterDesign design = MonsterDesign.of(this);
        if (design != null) return design.level();
        int total = attack + defense;
        if (total >= 4900) return 6;
        if (total >= 4050) return 5;
        if (total >= 3200) return 4;
        if (total >= 2400) return 3;
        if (total >= 1600) return 2;
        return 1;
    }
}
