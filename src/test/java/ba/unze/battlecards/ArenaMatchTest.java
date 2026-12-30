package ba.unze.battlecards;

import ba.unze.battlecards.config.ArenaRules;
import ba.unze.battlecards.model.*;
import ba.unze.battlecards.service.ArenaMatch;
import ba.unze.battlecards.service.ArenaCueTier;
import org.junit.jupiter.api.Test;

import java.util.*;
import static ba.unze.battlecards.service.ArenaMatch.Action.DEPLOY;
import static ba.unze.battlecards.service.ArenaMatch.Action.SWITCH;
import static ba.unze.battlecards.service.ArenaMatch.Action.BATTLE;
import static ba.unze.battlecards.service.ArenaMatch.Action.END_TURN;
import static ba.unze.battlecards.service.ArenaMatch.Action.CONCEDE;
import static ba.unze.battlecards.service.ArenaMatch.Stance.*;
import static org.junit.jupiter.api.Assertions.*;

class ArenaMatchTest {
    private Card card(String name, int atk, int def) {
        return Card.custom(name, "Ember", Rarity.COMMON, atk, def, "Test creature.", 6);
    }

    private ArenaMatch match(Card player, Card rival, ArenaDifficulty difficulty, long seed) {
        return new ArenaMatch(1, "Test deck", Collections.nCopies(10, player), "Rival",
            Collections.nCopies(10, rival), difficulty, ArenaRules.legacyDefaults(), new Random(seed));
    }

    private void act(ArenaMatch match, ArenaMatch.Action action, int lane, int target, int card, ArenaMatch.Stance stance) {
        var view = match.view();
        match.act(view.matchId(), view.revision(), action, lane, target, card, stance);
    }

    private void deploy(ArenaMatch match, int lane, ArenaMatch.Stance stance) { act(match, DEPLOY, lane, -1, 0, stance); }
    private void end(ArenaMatch match) { act(match, END_TURN, -1, -1, -1, STRIKE); }

    @Test void soundTierReflectsRarityAndStrengthWithoutDisclosingHiddenCards() {
        var weakest = card("Weak creature", 400, 500);
        var rare = Card.custom("Rare creature", "Ember", Rarity.RARE, 800, 300, "Test.", 6);
        var strong = card("Strong creature", 2350, 1800);
        var legendary = Card.custom("Legendary creature", "Ember", Rarity.ASTRAL_RARE, 800, 300, "Test.", 6);
        assertEquals(ArenaCueTier.STANDARD, ArenaCueTier.forCard(weakest, 0));
        assertEquals(ArenaCueTier.REFINED, ArenaCueTier.forCard(rare, 0));
        assertEquals(ArenaCueTier.POWERFUL, ArenaCueTier.forCard(strong, 0));
        assertEquals(ArenaCueTier.LEGENDARY, ArenaCueTier.forCard(legendary, 0));
        assertEquals(ArenaCueTier.LEGENDARY, ArenaCueTier.forCard(weakest, 2800));
        assertEquals(ArenaCueTier.STANDARD, ArenaCueTier.forCard(null, 9999));
        var game = match(rare, weakest, ArenaDifficulty.NORMAL, 13);
        deploy(game, 0, STRIKE);
        var event = game.view().events().stream().filter(e -> e.type().equals("DEPLOY")).findFirst().orElseThrow();
        assertEquals(ArenaCueTier.REFINED, event.audioTier());
    }

    @Test void placementPositionControlsEffectiveStatsAndUndo() {
        var m = match(card("Sentinel", 1300, 400), card("Rival", 800, 300), ArenaDifficulty.NORMAL, 10);
        deploy(m, 0, GUARD);
        var guard = m.view().lanes().getFirst().player();
        assertEquals(GUARD, guard.stance());
        assertEquals(1150, guard.attack());
        assertEquals(650, guard.defense());
        assertTrue(m.view().canUndo());
        act(m, ArenaMatch.Action.UNDO, -1, -1, -1, STRIKE);
        assertNull(m.view().lanes().getFirst().player());
        assertEquals(3, m.view().energy());
        deploy(m, 0, STRIKE);
        var strike = m.view().lanes().getFirst().player();
        assertEquals(STRIKE, strike.stance());
        assertEquals(1400, strike.attack());
        assertEquals(300, strike.defense());
    }

    @Test void openingEnergyMultipleDeploymentsAndPhaseLimits() {
        var m = match(card("Sentinel", 1300, 400), card("Rival", 800, 300), ArenaDifficulty.HARD, 10);
        assertEquals(6000, m.view().playerCore());
        assertEquals(4, m.view().hand().size());
        assertEquals(3, m.view().energy());
        deploy(m, 0, STRIKE);
        deploy(m, 1, GUARD);
        deploy(m, 2, STRIKE);
        assertEquals(0, m.view().energy());
        assertEquals(1, m.view().hand().size());
        assertFalse(m.view().lanes().getFirst().player().ready());
        assertTrue(m.view().previews().isEmpty());
        assertThrows(IllegalArgumentException.class, () -> act(m, ArenaMatch.Action.STRIKE, 0, -1, -1, STRIKE));
        end(m);
        assertEquals(4, m.view().energy());
        assertTrue(m.view().lanes().getFirst().player().ready());
        act(m, SWITCH, 1, -1, -1, STRIKE);
        assertThrows(IllegalArgumentException.class, () -> act(m, SWITCH, 1, -1, -1, STRIKE));
        act(m, BATTLE, -1, -1, -1, STRIKE);
        assertThrows(IllegalArgumentException.class, () -> deploy(m, 0, STRIKE));
    }

    @Test void previewAndResolverAgreeAndDirectAttackRequiresEmptyField() {
        var m = match(card("Sentinel", 1300, 400), card("Rival", 800, 300), ArenaDifficulty.HARD, 12);
        deploy(m, 2, STRIKE); end(m);
        assertFalse(m.view().isRivalFieldEmpty());
        assertThrows(IllegalArgumentException.class, () -> act(m, ArenaMatch.Action.STRIKE, 2, -1, -1, STRIKE));
        var p = m.view().previews().stream().filter(a -> a.lane() == 2 && a.target() != 2).findFirst().orElseThrow();
        assertTrue(p.targetFalls()); assertFalse(p.sourceFalls());
        var before = m.view();
        act(m, ArenaMatch.Action.STRIKE, p.lane(), p.target(), -1, STRIKE);
        assertEquals(before.rivalCore() - p.damageToDefender(), m.view().rivalCore());
        assertEquals(before.playerCore() - p.damageToAttacker(), m.view().playerCore());
        assertNull(m.view().lanes().get(p.target()).rival());
        assertFalse(m.view().lanes().get(2).player().ready());
        assertThrows(IllegalArgumentException.class, () -> m.act(before.matchId(), before.revision(), END_TURN, -1, -1, STRIKE));
    }

    @Test void equalStrikeDestroysBothWithoutDamage() {
        var m = match(card("Sentinel", 1300, 400), card("Equal", 1300, 400), ArenaDifficulty.HARD, 8);
        deploy(m, 0, STRIKE); end(m);
        var p = m.view().previews().stream().filter(a -> a.opposingStat().equals("ATK")).findFirst().orElseThrow();
        assertTrue(p.sourceFalls()); assertTrue(p.targetFalls());
        act(m, ArenaMatch.Action.STRIKE, p.lane(), p.target(), -1, STRIKE);
        assertNull(m.view().lanes().get(p.lane()).player());
        assertNull(m.view().lanes().get(p.target()).rival());
        assertEquals(6000, m.view().playerCore()); assertEquals(6000, m.view().rivalCore());
    }

    @Test void guardBlocksOverflowAndCountersWeakerAttacks() {
        var m = match(card("Sentinel", 1300, 400), card("Wall", 100, 1800), ArenaDifficulty.HARD, 5);
        deploy(m, 0, STRIKE); end(m);
        var p = m.view().previews().stream().filter(a -> a.opposingStat().equals("DEF")).findFirst().orElseThrow();
        assertFalse(p.sourceFalls()); assertFalse(p.targetFalls());
        assertEquals(0, p.damageToDefender()); assertEquals(400, p.damageToAttacker());
        act(m, ArenaMatch.Action.STRIKE, p.lane(), p.target(), -1, STRIKE);
        assertEquals(6000, m.view().rivalCore()); assertEquals(5600, m.view().playerCore());
        assertTrue(m.view().events().stream().anyMatch(e -> e.type().equals("BLOCK")));
        var strong = match(card("Brawler", 2200, 100), card("Wall", 100, 1400), ArenaDifficulty.HARD, 7);
        deploy(strong, 0, STRIKE); end(strong);
        var q = strong.view().previews().stream().filter(a -> a.opposingStat().equals("DEF")).findFirst().orElseThrow();
        assertTrue(q.targetFalls()); assertEquals(0, q.damageToDefender());
        act(strong, ArenaMatch.Action.STRIKE, q.lane(), q.target(), -1, STRIKE);
        assertEquals(6000, strong.view().rivalCore());
    }

    @Test void concedeCompletionAndDifficultySimulation() {
        var m = match(card("Sentinel", 1300, 400), card("Rival", 850, 700), ArenaDifficulty.NORMAL, 0);
        act(m, CONCEDE, -1, -1, -1, STRIKE);
        assertEquals(ArenaOutcome.DEFEAT, m.completion().outcome());
        assertFalse(m.view().isActive());
        assertThrows(IllegalArgumentException.class, () -> end(m));
        for (ArenaDifficulty difficulty : ArenaDifficulty.values()) {
            for (long seed = 0; seed < 12; seed++) {
                var game = match(card("Sentinel", 1650, 300), card("Rival", 1300, 700), difficulty, seed);
                int n = 0;
                while (game.view().isActive() && n++ < 300) {
                    var v = game.view();
                    if (v.canDeploy()) {
                        var lane = v.lanes().stream().filter(l -> l.player() == null).findFirst().orElseThrow();
                        int affordable = 0;
                        while (v.costs().get(affordable) > v.energy()) affordable++;
                        act(game, DEPLOY, lane.index(), -1, affordable, STRIKE);
                    } else {
                        var best = v.previews().stream().filter(p -> !p.sourceFalls() && (p.targetFalls() || p.damageToDefender() > 0))
                            .max(Comparator.comparingInt(ArenaMatch.AttackPreview::damageToDefender)).orElse(null);
                        if (best == null) end(game); else act(game, ArenaMatch.Action.STRIKE, best.lane(), best.target(), -1, STRIKE);
                    }
                    assertTrue(game.view().hand().size() <= 6);
                    assertTrue(game.view().energy() >= 0 && game.view().energy() <= 6);
                }
                assertFalse(game.view().isActive(), difficulty + " seed " + seed);
                assertNotNull(game.completion());
                assertTrue(game.completion().rounds() <= 24);
            }
        }
    }


    private ArenaMatch supportMatch(List<ArenaTactic> tactics, long seed) {
        List<Card> own = new ArrayList<>();
        own.addAll(Collections.nCopies(4, card("Sentinel", 1300, 400)));
        tactics.forEach(t -> own.add(Card.support(t)));
        // Preserve catalogue quantities/identities; search for a deterministic hand that contains the test cards.
        for (long i = seed; i < seed+1000; i++) {
            var m = new ArenaMatch(1,"Arcane deck",own,"Rival",Collections.nCopies(6,card("Rival",800,300)),
                ArenaDifficulty.HARD,ArenaRules.legacyDefaults(),new Random(i));
            if (m.view().tactics().size() == tactics.size()) return m;
        }
        throw new AssertionError("No test hand");
    }
    private int index(ArenaMatch m, ArenaTactic tactic) {
        return m.view().tactics().stream().filter(t -> t.card().getTactic() == tactic).findFirst().orElseThrow().index();
    }
    @Test void collectedSupportCardsUseRealHandIndicesAndSharedZones() {
        var m = supportMatch(List.of(ArenaTactic.WAR_CHANT, ArenaTactic.AEGIS_SEAL), 12);
        var v = m.view();
        assertEquals(4, v.hand().size());
        int creature = java.util.stream.IntStream.range(0,v.hand().size()).filter(i -> !v.hand().get(i).isSupport()).findFirst().orElseThrow();
        int magic = index(m, ArenaTactic.WAR_CHANT);
        assertThrows(IllegalArgumentException.class, () -> act(m, DEPLOY, 0,-1,magic,STRIKE));
        act(m, DEPLOY,0,-1,creature,STRIKE);
        act(m, ArenaMatch.Action.TACTIC,2,-1,index(m,ArenaTactic.WAR_CHANT),STRIKE);
        assertEquals(ArenaTactic.WAR_CHANT,m.view().playerSupport().get(2).card().getTactic());
        assertThrows(IllegalArgumentException.class, () -> act(m,ArenaMatch.Action.TACTIC,2,-1,index(m,ArenaTactic.AEGIS_SEAL),STRIKE));
        act(m, ArenaMatch.Action.TACTIC,0,-1,index(m,ArenaTactic.AEGIS_SEAL),STRIKE);
        assertEquals(ArenaTactic.AEGIS_SEAL,m.view().playerSupport().get(0).card().getTactic());
        assertEquals(0,m.view().energy());
        assertEquals(1,m.view().hand().size());
        end(m);
        var preview = m.view().previews().stream().filter(a -> a.lane()==0).findFirst().orElseThrow();
        assertTrue(preview.modifiers().contains("War Chant: +450 ATK"));
        assertNull(preview.triggeredTrap());
        act(m,ArenaMatch.Action.STRIKE,preview.lane(),preview.target(),-1,STRIKE);
        assertTrue(m.view().playerSupport().get(2).isEmpty());
        assertTrue(m.view().playerDiscard()>0);
        assertFalse(m.view().canUndo());
    }
    @Test void undoRestoresCardOrderEnergyAndPreviousDeployments() {
        var m = supportMatch(List.of(ArenaTactic.WAR_CHANT,ArenaTactic.AEGIS_SEAL),22);
        var first = m.view();
        int monster = java.util.stream.IntStream.range(0,first.hand().size()).filter(i -> !first.hand().get(i).isSupport()).findFirst().orElseThrow();
        act(m,DEPLOY,1,-1,monster,STRIKE);
        act(m,ArenaMatch.Action.TACTIC,1,-1,index(m,ArenaTactic.AEGIS_SEAL),STRIKE);
        assertTrue(m.view().canUndo());
        act(m,ArenaMatch.Action.UNDO,-1,-1,-1,STRIKE);
        assertTrue(m.view().playerSupport().get(1).isEmpty());
        assertNotNull(m.view().lanes().get(1).player());
        act(m,ArenaMatch.Action.UNDO,-1,-1,-1,STRIKE);
        assertEquals(first.hand(),m.view().hand());
        assertEquals(first.energy(),m.view().energy());
        assertEquals(0,m.view().deployments());
        assertNull(m.view().lanes().get(1).player());
        assertFalse(m.view().canUndo());
        assertThrows(IllegalArgumentException.class,()->act(m,ArenaMatch.Action.UNDO,-1,-1,-1,STRIKE));
    }
    @Test void instantMagicConsumesCardAndCannotBeUndone() {
        var m = supportMatch(List.of(ArenaTactic.EMBER_PULSE,ArenaTactic.TIDAL_INSIGHT),33);
        act(m,ArenaMatch.Action.TACTIC,0,-1,index(m,ArenaTactic.TIDAL_INSIGHT),STRIKE);
        assertEquals(4,m.view().hand().size());
        assertEquals(1,m.view().playerDeck());
        assertEquals(1,m.view().playerDiscard());
        act(m,ArenaMatch.Action.TACTIC,1,-1,index(m,ArenaTactic.EMBER_PULSE),STRIKE);
        assertEquals(m.view().coreMax()-300,m.view().rivalCore());
        assertEquals(2,m.view().playerDiscard());
        assertFalse(m.view().canUndo());
    }
    @Test void setTrapReactsToEnemyAttackAndDiscards() {
        var m=supportMatch(List.of(ArenaTactic.AEGIS_SEAL,ArenaTactic.MENDING_SIGIL),7);
        act(m,ArenaMatch.Action.TACTIC,0,-1,index(m,ArenaTactic.AEGIS_SEAL),STRIKE);
        end(m);end(m);
        assertTrue(m.view().playerSupport().getFirst().isEmpty());
        assertTrue(m.view().events().stream().anyMatch(e->e.type().equals("TRAP_TRIGGER") && e.side().equals("PLAYER")));
        assertTrue(m.view().playerCore()<m.view().coreMax());
        int before=m.view().playerCore();
        act(m,ArenaMatch.Action.TACTIC,0,-1,index(m,ArenaTactic.MENDING_SIGIL),STRIKE);
        assertEquals(Math.min(m.view().coreMax(),before+550),m.view().playerCore());
    }
}
