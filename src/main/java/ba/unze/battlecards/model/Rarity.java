package ba.unze.battlecards.model;
public enum Rarity {
    COMMON(50), UNCOMMON(28), RARE(15), EPIC(6), LEGENDARY(1);
    private final int weight;
    Rarity(int weight) { this.weight = weight; }
    public int getWeight() { return weight; }
    public String getLabel() { return name().charAt(0) + name().substring(1).toLowerCase(); }
}
