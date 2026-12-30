package ba.unze.battlecards.model;

/** Stable catalogue identities for the original support cards. */
public enum ArenaTactic {
    WAR_CHANT(Kind.MAGIC, "War Chant", 1, 350, 450, "Keep this card face-up in your Spell/Trap Zone. Your next attacking monster gains 350 ATK during that battle, or 450 ATK if it is Ember. Send this card to the Graveyard when the attack resolves.", "Ember", Rarity.COMMON, 76),
    MENDING_SIGIL(Kind.MAGIC, "Mending Sigil", 2, 550, 850, "If your HP is below its starting value: recover 550 HP, or 850 HP if you control a Tide monster in Defense Position. Recovery cannot exceed your starting HP.", "Tide", Rarity.COMMON, 77),
    TIDAL_INSIGHT(Kind.MAGIC, "Tidal Insight", 1, 1, 2, "Draw 1 card. If you control a Tide monster, have at least 2 cards in your Deck and 2 free hand spaces, and your shared bonus-draw allowance is unused: automatically pay 700 HP (if you can); draw 2 cards instead, using that allowance.", "Tide", Rarity.RARE, 78),
    EMBER_PULSE(Kind.MAGIC, "Ember Pulse", 2, 300, 450, "Choose one effect: inflict 300 damage to your opponent (450 if you control an Ember Attack Position monster); OR pay 500 HP and target 1 card in an opposing Spell/Trap Zone; destroy it. An opposing Counter Trap can cancel removal.", "Ember", Rarity.SUPER_RARE, 79),
    AEGIS_SEAL(Kind.TRAP, "Aegis Seal", 1, 650, 650, "When an opposing attack would inflict battle damage to you: reduce that damage by up to 650. This does not prevent monster destruction.", "Hollow", Rarity.COMMON, 80),
    SNARE_RUNE(Kind.TRAP, "Snare Rune", 1, 450, 450, "When an opposing monster attacks a monster you control and would destroy it by battle: the attacking monster loses 450 ATK for that battle, before damage is calculated.", "Hollow", Rarity.RARE, 81),
    MIRROR_WARD(Kind.TRAP, "Mirror Ward", 2, 1100, 250, "When your opponent attacks you directly: reduce that attack's damage by up to 1100; inflict 250 damage to your opponent.", "Hollow", Rarity.SUPER_RARE, 82),
    THORN_REBUKE(Kind.TRAP, "Thorn Rebuke", 1, 400, 350, "When an opposing monster attacks your Defense Position monster: inflict 400 damage to your opponent. If your defending monster is Ironwood, the attacker also loses 350 ATK for that battle.", "Ironwood", Rarity.RARE, 83),
    FORGED_MOMENTUM(Kind.MAGIC, "Forged Momentum", 1, 250, 400, "Keep this card face-up until your next attack against a Defense Position monster. Your attacker gains 150 ATK and can inflict up to 250 piercing damage (250 ATK and 400 piercing damage if Ember). Use the higher piercing limit, not both. Send this card to the Graveyard after that attack.", "Ember", Rarity.RARE, 84),
    CINDER_COVENANT(Kind.MAGIC, "Cinder Covenant", 2, 350, 350, "If you control at least 2 monsters: each Attack Position monster you control gains 200 ATK until its next resolved battle, or 350 ATK if Ember. Only the highest Rally bonus applies to each monster.", "Ember", Rarity.SUPER_RARE, 85),
    CURRENT_COMPASS(Kind.MAGIC, "Current Compass", 1, 3, 3, "Choose 1 Level 2 or lower monster from your Deck and add it to your hand. If you control a Tide monster, choose a Level 3 or lower Tide monster instead. Uses your shared bonus-draw allowance (once per turn).", "Tide", Rarity.COMMON, 86),
    MIST_GATE(Kind.MAGIC, "Mist Gate", 2, 3, 3, "Pay 350 HP and target 1 opposing Level 2 or lower monster; return it to its owner's hand. If you control a Tide monster, you may target Level 3 or lower and pay no HP. The opponent must have hand space; Anchor-protected monsters are ineligible. Shares Recall's once-per-turn limit.", "Tide", Rarity.SUPER_RARE, 87),
    GRAVE_LANTERN(Kind.MAGIC, "Grave Lantern", 1, 2, 2, "Choose 1 Level 2 or lower monster in your Graveyard; add it to your hand. If the chosen monster is Hollow, you control another Hollow monster, an empty Monster Zone exists and your Special Summon is available: Special Summon it in Defense Position instead. Uses the shared recovery allowance (once per round).", "Hollow", Rarity.COMMON, 88),
    VEIL_PACT(Kind.MAGIC, "Veil Pact", 2, 350, 350, "Pay 400 HP (no cost if you control a Hollow monster) and target 1 opposing monster not already weakened by 350 or more; change it to Defense Position, negate its monster effect and reduce its ATK/DEF by 350 until its next resolved battle ends.", "Hollow", Rarity.RARE, 89),
    VERDANT_BULWARK(Kind.MAGIC, "Verdant Bulwark", 1, 250, 250, "While this card is face-up, all Ironwood monsters you control in Defense Position gain 250 DEF. Send this card to the Graveyard when the first such monster's battle resolves.", "Ironwood", Rarity.COMMON, 90),
    THORN_REBIRTH(Kind.MAGIC, "Thorn Rebirth", 2, 3, 300, "If you control an Ironwood Defense Position monster: choose 1 Level 3 or lower Ironwood monster in your Graveyard; add it to your hand and recover 300 HP. Uses the shared recovery allowance (once per round).", "Ironwood", Rarity.RARE, 91),
    ASHEN_AMBUSH(Kind.TRAP, "Ashen Ambush", 1, 350, 200, "When an opposing monster of Level 4 or lower would destroy your Level 2 or lower monster by battle: after that battle resolves, destroy the attacker if it survived. If your destroyed monster was Ember, this also affects Level 5 attackers. Battle damage still applies.", "Ember", Rarity.COMMON, 92),
    FURNACE_ECHO(Kind.TRAP, "Furnace Echo", 1, 250, 250, "When an opposing Spell would destroy a card in your Spell/Trap Zone: cancel that destruction and inflict 250 damage to your opponent. The Spell's paid cost is not refunded. This Trap is consumed.", "Ember", Rarity.RARE, 93),
    RIPTIDE_BIND(Kind.TRAP, "Riptide Bind", 1, 500, 500, "When an opposing Level 7 or higher monster declares an attack: cancel the attack and change that monster to Defense Position. If you control a Tide monster, this also affects Level 4 or higher attackers.", "Tide", Rarity.COMMON, 94),
    UNDERTOW_GATE(Kind.TRAP, "Undertow Gate", 2, 3, 3, "When an opposing Level 3 or lower monster attacks your Tide Defense Position monster: after damage calculation, if the attacker survived and its owner has hand space, return the attacker to its owner's hand.", "Tide", Rarity.SUPER_RARE, 95),
    PHANTOM_TOLL(Kind.TRAP, "Phantom Toll", 1, 350, 250, "When your opponent Summons a Level 7 or higher monster from hand (Level 5 or higher if you control Hollow): inflict 350 damage to your opponent; that monster loses at least 250 ATK and DEF until its next resolved battle.", "Hollow", Rarity.RARE, 96),
    CRYPT_REVERSAL(Kind.TRAP, "Crypt Reversal", 2, 650, 650, "When a monster you control of Level 3 or lower, or a Hollow monster of any Level, would be destroyed by an opposing attack: prevent that monster's battle destruction. Battle damage and other battle results still apply.", "Hollow", Rarity.SUPER_RARE, 97),
    ROOTSNARE(Kind.TRAP, "Rootsnare", 2, 450, 200, "When an opposing monster attacks your Ironwood Defense Position monster and would destroy it: the attacker loses 450 ATK for that battle. If it survives, its ATK and DEF are reduced by at least 200 until its next resolved battle.", "Ironwood", Rarity.RARE, 98),
    CANOPY_SANCTUARY(Kind.TRAP, "Canopy Sanctuary", 2, 350, 300, "When an opposing monster attacks your Defense Position monster: your defending monster gains 250 DEF for that battle. If it is Ironwood, it gains 350 DEF instead; after the battle, recover 300 HP if you survived.", "Ironwood", Rarity.SUPER_RARE, 99);

    public enum Kind { MAGIC, TRAP }
    private final Kind kind;
    private final String label;
    private final int cost, power, synergyPower;
    private final String description, element;
    private final Rarity rarity;
    private final int artIndex;

    ArenaTactic(Kind kind, String label, int cost, int power, int synergyPower, String description, String element, Rarity rarity, int artIndex) {
        this.kind = kind; this.label = label; this.cost = cost;
        this.power = power;
        this.synergyPower = synergyPower; this.description = description;
        this.element = element; this.rarity = rarity; this.artIndex = artIndex;
    }
    public boolean isPersistent() {
        return kind == Kind.TRAP || this == WAR_CHANT || this == FORGED_MOMENTUM || this == VERDANT_BULWARK;
    }
    public String getActivationLabel() {
        if (kind == Kind.TRAP) return this == FURNACE_ECHO ? "Counter Trap" : "Normal Trap";
        return isPersistent() ? "Continuous Spell" : "Normal Spell";
    }
    public Kind getKind() { return kind; }
    public String getLabel() { return label; }
    public int getCost() { return cost; }
    public int getPower() { return power; }
    public int getSynergyPower() { return synergyPower; }
    public int power(boolean synergy) { return synergy ? synergyPower : power; }
    public String getDescription() { return description; }
    /** Compact card-face rule; the inspector always displays the complete rule above. */
    public String getShortDescription() {
        return switch (this) {
            case WAR_CHANT -> "Next attack: +350 ATK (+450 Ember).";
            case MENDING_SIGIL -> "Heal 550 HP; 850 with Tide Guard.";
            case TIDAL_INSIGHT -> "Draw 1; Tide +700 HP cost: draw 2 (shared bonus).";
            case EMBER_PULSE -> "300/450 damage OR pay 500 HP to break support.";
            case AEGIS_SEAL -> "Next damaging attack: absorb up to 650 core damage.";
            case SNARE_RUNE -> "Threatened ally: attacker -450 ATK.";
            case MIRROR_WARD -> "Direct attack: absorb 1100; retaliate 250.";
            case THORN_REBUKE -> "Guard attacked: retaliate 400; Ironwood also -350 attacker ATK.";
            case FORGED_MOMENTUM -> "Next attack vs Guard: +150 ATK, Pierce 250; Ember 250/400.";
            case CINDER_COVENANT -> "2+ allies: Strike allies +200 ATK; Ember +350.";
            case CURRENT_COMPASS -> "Choose Level 2 or lower from Deck; with Tide, choose Tide Level 3 or lower.";
            case MIST_GATE -> "Return foe Lv 2 or lower for 350 HP; Tide Lv 3 free.";
            case GRAVE_LANTERN -> "Choose Level 2 or lower from Graveyard; Hollow synergy can revive.";
            case VEIL_PACT -> "Seal foe, force Guard, -350 ATK/DEF; 400 HP unless Hollow.";
            case VERDANT_BULWARK -> "Ironwood Guards +250 DEF until one is attacked.";
            case THORN_REBIRTH -> "Ironwood Guard: recover Ironwood Lv 3 or lower; heal 300.";
            case ASHEN_AMBUSH -> "If Level 2 or lower ally falls: destroy attacker Level 4 or lower (5 if Ember).";
            case FURNACE_ECHO -> "Cancel Spell support destruction; inflict 250 damage.";
            case RIPTIDE_BIND -> "Interrupt Lv 7+ attack, force Guard. Tide ally: Lv 4+.";
            case UNDERTOW_GATE -> "Lv 3 or lower attacks Tide Guard: surviving attacker returns.";
            case PHANTOM_TOLL -> "Enemy Lv 7+ summon: 350 damage, weaken 250. Hollow: Lv 5+.";
            case CRYPT_REVERSAL -> "Protect Level 3 or lower ally or any Hollow from battle destruction.";
            case ROOTSNARE -> "Ironwood Guard threatened: -450 ATK; surviving attacker weakened 200.";
            case CANOPY_SANCTUARY -> "Guard attacked: +250 DEF; Ironwood +350 and heal 300.";
        };
    }
    public String getElement() { return element; }
    public Rarity getRarity() { return rarity; }
    public int getArtIndex() { return artIndex; }
}
