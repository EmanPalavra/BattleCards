package ba.unze.battlecards.service;

import ba.unze.battlecards.model.ArenaTactic;
import ba.unze.battlecards.model.Card;
import ba.unze.battlecards.model.MonsterDesign.Effect;

import java.util.*;

/** Builds a rival deck of the same size, with a balanced summon curve, support mix and copy cap. */
public final class RivalDeckBuilder {
    private RivalDeckBuilder() {}

    public static List<Card> build(List<Card> catalogue, String element, int size, Random random) {
        if (size < DeckService.MIN_CARDS || size > DeckService.MAX_CARDS)
            throw new IllegalArgumentException("Invalid rival deck size.");
        var monsters = new ArrayList<>(catalogue.stream().filter(c -> !c.isRetired() && !c.isSupport()
            && c.getElementFamilyKey().equals(element)).toList());
        var support = new ArrayList<>(catalogue.stream().filter(c -> !c.isRetired() && c.isSupport()).toList());
        Collections.shuffle(monsters, random);
        Collections.shuffle(support, random);
        // Balance raw board presence with engine pieces: a cheap creature should not
        // be selected solely for having a synergistic effect.
        monsters.sort(Comparator.comparingDouble((Card c) -> -(
            Math.max(c.getAttack(), c.getDefense()) + Math.min(c.getAttack(), c.getDefense()) * .25
            + (synergyPriority(element, c.getEffect()) == 0 ? 300 : 0)
            + c.getAttack() * .22)));
        List<ArenaTactic> preference = supportPreference(element);
        support.sort(Comparator.comparingInt(c -> {
            int priority = preference.indexOf(c.getTactic());
            return priority < 0 ? preference.size() : priority;
        }));

        int supportCount = Math.min(size - DeckService.minimumMonsters(size), Math.max(1, (int) Math.round(size * .30)));
        var deck = new ArrayList<Card>(size);
        var counts = new HashMap<Card, Integer>();
        int magic = (supportCount + 1) / 2;
        var preferred = support.stream().filter(c -> preference.contains(c.getTactic())).toList();
        pick(deck, counts, preferred.stream().filter(c -> c.getTactic().getKind() == ArenaTactic.Kind.MAGIC).toList(), magic, 3);
        int missingMagic = magic - deck.size();
        pick(deck, counts, support.stream().filter(c -> c.getTactic().getKind() == ArenaTactic.Kind.MAGIC).toList(), missingMagic, 3);
        int trap = supportCount - deck.size();
        pick(deck, counts, preferred.stream().filter(c -> c.getTactic().getKind() == ArenaTactic.Kind.TRAP).toList(), trap, 3);
        pick(deck, counts, support, supportCount - deck.size(), 3);
        int monsterCount = size - deck.size();

        int cheap = Math.max(2, (int) Math.round(monsterCount * .50));
        int high = monsterCount >= 5 ? Math.max(1, (int) Math.round(monsterCount * .22)) : 0;
        int mid = Math.max(0, monsterCount - cheap - high);
        pick(deck, counts, monsters.stream().filter(c -> c.getRank() <= 3).toList(), cheap, 3);
        pick(deck, counts, monsters.stream().filter(c -> c.getRank() == 4).toList(), mid, 3);
        int boss = high >= 3 ? 1 : 0;
        int beforeHigh = deck.size();
        pick(deck, counts, monsters.stream().filter(c -> c.getTributeCount() == 1).toList(), high - boss, 3);
        pick(deck, counts, monsters.stream().filter(c -> c.getTributeCount() == 2).toList(), boss, 3);
        pick(deck, counts, monsters.stream().filter(c -> c.getTributeCount() > 0).toList(), high - (deck.size() - beforeHigh), 3);
        pick(deck, counts, monsters, size - deck.size(), 3);
        if (deck.size() != size || deck.stream().filter(c -> !c.isSupport()).count() < DeckService.minimumMonsters(size))
            throw new IllegalArgumentException("This rival is temporarily unavailable.");
        Collections.shuffle(deck, random);
        return List.copyOf(deck);
    }

    private static void pick(List<Card> deck, Map<Card,Integer> counts, List<Card> pool, int desired, int copies) {
        int remaining = desired;
        // Take distinct designs first, then repeat useful cards without exceeding the copy limit.
        for (int cap = 1; cap <= copies && remaining > 0; cap++) {
            for (Card card : pool) {
                if (remaining == 0) return;
                int count = counts.getOrDefault(card, 0);
                if (count >= cap) continue;
                deck.add(card);
                counts.put(card, count + 1);
                remaining--;
            }
        }
    }

    private static int synergyPriority(String element, Effect effect) {
        return switch (element) {
            case "ember" -> Set.of(Effect.RALLY, Effect.REFUND, Effect.PURSUIT, Effect.OVERHEAT, Effect.PIERCE, Effect.EXPOSE, Effect.VANGUARD, Effect.HARMONY, Effect.FAMILIAR, Effect.PURGE, Effect.RECRUIT, Effect.SPARK, Effect.MOMENTUM, Effect.TRIBUTE_RALLY).contains(effect) ? 0 : 1;
            case "tide" -> Set.of(Effect.CHANNEL, Effect.SEARCH, Effect.RELAY, Effect.RECALL, Effect.ANCHOR, Effect.HUNTER, Effect.BOND, Effect.PIERCE, Effect.FAMILIAR, Effect.WELLSPRING, Effect.LOCKDOWN, Effect.RIPTIDE, Effect.TIDAL_GUARD, Effect.PUNISH).contains(effect) ? 0 : 1;
            case "hollow" -> Set.of(Effect.RECLAIM, Effect.SALVAGE, Effect.RELAY, Effect.BREACH, Effect.AMBUSH, Effect.CURSE, Effect.BACKLASH, Effect.VENGEANCE, Effect.RECRUIT, Effect.PURGE, Effect.LOCKDOWN, Effect.GRAVEHUNTER, Effect.EFFECT_HUNTER, Effect.PUNISH).contains(effect) ? 0 : 1;
            case "ironwood" -> Set.of(Effect.REFUND, Effect.BASTION, Effect.BOND, Effect.ROOT, Effect.DRAIN, Effect.WARD, Effect.ANCHOR, Effect.MEDITATE, Effect.HARMONY, Effect.RELAY, Effect.VANGUARD, Effect.BREACH, Effect.RECRUIT, Effect.FAMILIAR, Effect.WELLSPRING).contains(effect) ? 0 : 1;
            default -> 1;
        };
    }

    private static List<ArenaTactic> supportPreference(String element) {
        return switch (element) {
            case "ember" -> List.of(ArenaTactic.WAR_CHANT, ArenaTactic.FORGED_MOMENTUM, ArenaTactic.CINDER_COVENANT, ArenaTactic.EMBER_PULSE, ArenaTactic.ASHEN_AMBUSH, ArenaTactic.FURNACE_ECHO, ArenaTactic.SNARE_RUNE, ArenaTactic.AEGIS_SEAL);
            case "tide" -> List.of(ArenaTactic.TIDAL_INSIGHT, ArenaTactic.CURRENT_COMPASS, ArenaTactic.MIST_GATE, ArenaTactic.MENDING_SIGIL, ArenaTactic.RIPTIDE_BIND, ArenaTactic.UNDERTOW_GATE, ArenaTactic.SNARE_RUNE, ArenaTactic.MIRROR_WARD);
            case "hollow" -> List.of(ArenaTactic.GRAVE_LANTERN, ArenaTactic.VEIL_PACT, ArenaTactic.EMBER_PULSE, ArenaTactic.WAR_CHANT, ArenaTactic.PHANTOM_TOLL, ArenaTactic.CRYPT_REVERSAL, ArenaTactic.SNARE_RUNE, ArenaTactic.AEGIS_SEAL);
            case "ironwood" -> List.of(ArenaTactic.VERDANT_BULWARK, ArenaTactic.THORN_REBIRTH, ArenaTactic.WAR_CHANT, ArenaTactic.MENDING_SIGIL, ArenaTactic.THORN_REBUKE, ArenaTactic.ROOTSNARE, ArenaTactic.CANOPY_SANCTUARY, ArenaTactic.SNARE_RUNE);
            default -> List.of();
        };
    }
}
