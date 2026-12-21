package ba.unze.battlecards.model;

public enum PackCover {
    EMBER("Ember Court", "ember"),
    TIDE("Tide Archive", "tide"),
    HOLLOW("Hollow Vault", "hollow"),
    IRONWOOD("Ironwood March", "ironwood");

    private final String label;
    private final String fileName;

    PackCover(String label, String fileName) {
        this.label = label;
        this.fileName = fileName;
    }

    public String getLabel() { return label; }
    public String getFileName() { return fileName; }
}
