package ba.unze.battlecards.model;

public enum ArenaDifficulty {
    EASY("Easy", "Learning the field; simple decisions and occasional mistakes."),
    NORMAL("Normal", "Efficient deployment and sensible matchups."),
    HARD("Hard", "Evaluates effects, targets and defensive positions."),
    EXPERT("Expert", "Plans several actions ahead using public information.");

    private final String label;
    private final String description;

    ArenaDifficulty(String label, String description) {
        this.label = label;
        this.description = description;
    }

    public String getLabel() { return label; }
    public String getDescription() { return description; }
}
