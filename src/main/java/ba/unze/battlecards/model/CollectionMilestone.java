package ba.unze.battlecards.model;

public enum CollectionMilestone {
    TEN_CARDS(1, "Collector's first ten", "Collect 10 different active cards.", 100),
    THIRTY_FIVE_CARDS(2, "Seasoned collector", "Collect 35 different active cards.", 250),
    FIRST_ASTRAL(4, "First Astral Rare", "Own an Astral Rare card.", 350),
    FIRST_EDITION(8, "First Edition complete", "Collect every active First Edition and expansion card.", 500);

    private final int flag;
    private final String label;
    private final String description;
    private final int coins;

    CollectionMilestone(int flag, String label, String description, int coins) {
        this.flag = flag;
        this.label = label;
        this.description = description;
        this.coins = coins;
    }

    public int getFlag() { return flag; }
    public String getLabel() { return label; }
    public String getDescription() { return description; }
    public int getCoins() { return coins; }
}
