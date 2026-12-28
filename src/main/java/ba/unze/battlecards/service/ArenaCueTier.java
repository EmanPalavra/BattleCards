package ba.unze.battlecards.service;

import ba.unze.battlecards.model.Card;

/** Presentation-only audio intensity; never changes combat statistics or card costs. */
public enum ArenaCueTier {
    STANDARD, REFINED, POWERFUL, LEGENDARY;

    public static ArenaCueTier forCard(Card card, int attackImpact) {
        // A hidden rival trap and card-less events must not reveal the card's rarity.
        if (card == null) return STANDARD;
        ArenaCueTier rarity = switch (card.getRarity()) {
            case COMMON -> STANDARD;
            case RARE, SUPER_RARE -> REFINED;
            case ULTRA_RARE, SECRET_RARE -> POWERFUL;
            case ULTIMATE_RARE, ASTRAL_RARE -> LEGENDARY;
        };
        if (card.isSupport()) return rarity;
        int power = Math.max(attackImpact, Math.max(card.getAttack(), card.getDefense()));
        int rank = card.getRank();
        ArenaCueTier strength = rank >= 6 || power >= 2800 ? LEGENDARY
            : rank >= 5 || power >= 2200 ? POWERFUL
            : rank >= 3 || power >= 1600 ? REFINED : STANDARD;
        return rarity.ordinal() >= strength.ordinal() ? rarity : strength;
    }
}
