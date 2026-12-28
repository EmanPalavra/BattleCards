package ba.unze.battlecards.service;

public final class PlayerProgression {
    public static final int MAX_LEVEL = 100;

    private PlayerProgression() {}

    public record Level(int number, String title, long experience, long withinLevel, long needed,
                        long remaining, int percent, boolean maximum) {}

    // Level one starts at zero XP; each subsequent level costs 50 XP more than the previous one.
    public static long threshold(int level) {
        if (level < 1 || level > MAX_LEVEL) throw new IllegalArgumentException("Invalid level.");
        long completed = level - 1L;
        return 25 * completed * (completed + 5);
    }

    public static Level level(long experience) {
        long xp = Math.max(0, experience);
        int level = 1;
        while (level < MAX_LEVEL && xp >= threshold(level + 1)) level++;
        String title = level >= 100 ? "Legend" : level >= 60 ? "Sovereign" : level >= 35 ? "Ascendant"
            : level >= 20 ? "Champion" : level >= 10 ? "Vanguard" : level >= 5 ? "Adept" : "Initiate";
        boolean maximum = level == MAX_LEVEL;
        long within = xp - threshold(level);
        long needed = maximum ? 0 : threshold(level + 1) - threshold(level);
        return new Level(level, title, xp, within, needed, maximum ? 0 : needed - within,
            maximum ? 100 : (int) (100 * within / needed), maximum);
    }
}