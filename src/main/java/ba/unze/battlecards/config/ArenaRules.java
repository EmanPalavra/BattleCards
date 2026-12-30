package ba.unze.battlecards.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("battlecards.arena")
public record ArenaRules(
    @DefaultValue("6000") int startingHp,
    @DefaultValue("4") int startingHand,
    @DefaultValue("6") int handLimit,
    @DefaultValue("3") int lanes,
    @DefaultValue("3") int startingEnergy,
    @DefaultValue("6") int maxEnergy,
    @DefaultValue("40") int roundLimit,
    @DefaultValue("5") int dailyRewardLimit,
    @DefaultValue("35") int easyReward,
    @DefaultValue("55") int normalReward,
    @DefaultValue("80") int hardReward,
    @DefaultValue("110") int expertReward,
    @DefaultValue("true") boolean tacticalDuel
) {
    public ArenaRules {
        if (startingHp < 1000 || startingHp > 50000 || startingHand < 1 || startingHand > 6
            || handLimit < startingHand || handLimit > 10 || lanes < 1 || lanes > 5
            || startingEnergy < 1 || maxEnergy < startingEnergy || maxEnergy > 10
            || roundLimit < 2 || roundLimit > 100 || dailyRewardLimit < 0 || dailyRewardLimit > 100
            || easyReward < 0 || normalReward < easyReward || hardReward < normalReward
            || expertReward < hardReward || expertReward > 10000) {
            throw new IllegalArgumentException("Invalid BattleCards arena configuration.");
        }
    }

    public static ArenaRules defaults() {
        return new ArenaRules(6000, 4, 6, 3, 3, 6, 40, 5, 35, 55, 80, 110, true);
    }

    /** Compatibility rules for regression tests of pre-duel combat mechanics. */
    public static ArenaRules legacyDefaults() {
        return new ArenaRules(6000, 4, 6, 3, 3, 6, 24, 5, 35, 55, 80, 110, false);
    }
}
