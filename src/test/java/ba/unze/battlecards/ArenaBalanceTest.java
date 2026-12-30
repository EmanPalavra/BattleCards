package ba.unze.battlecards;

import ba.unze.battlecards.config.ArenaRules;
import ba.unze.battlecards.model.*;
import ba.unze.battlecards.service.ArenaMatch;
import org.junit.jupiter.api.Test;

import java.util.*;
import static ba.unze.battlecards.service.ArenaMatch.Action.DEPLOY;
import static ba.unze.battlecards.service.ArenaMatch.Action.END_TURN;
import static ba.unze.battlecards.service.ArenaMatch.Action.TACTIC;
import static ba.unze.battlecards.service.ArenaMatch.Action.UNDO;
import static ba.unze.battlecards.service.ArenaMatch.Stance.*;
import static org.junit.jupiter.api.Assertions.*;

class ArenaBalanceTest {
    private static Card design(int index, String element) {
        var d = MonsterDesign.inventory().get(index);
        return new Card(d.name(), element, CardDesign.of(index).rarity(), d.attack(), d.defense(), "Test", index);
    }
    private static Card custom(String name, String element, int attack, int defense) {
        return Card.custom(name, element, Rarity.COMMON, attack, defense, "Test", 6);
    }
    private static ArenaMatch game(List<Card> opening, Card opponent) {
        var own = new ArrayList<>(opening);
        while (own.size() < 10) own.add(custom("Reserve", "Ember", 350, 300));
        // No-op shuffle makes specific opening combinations reproducible.
        var ordered = new Random(0) {
            @Override public int nextInt(int bound) { return bound - 1; }
        };
        return new ArenaMatch(1,"Test", own, "Rival", Collections.nCopies(10, opponent),
            ArenaDifficulty.HARD, ArenaRules.legacyDefaults(), ordered);
    }
    private static void action(ArenaMatch m, ArenaMatch.Action action, int lane, int target, int index, ArenaMatch.Stance stance) {
        var v = m.view();
        m.act(v.matchId(), v.revision(), action, lane, target, index, stance);
    }
    private static void deploy(ArenaMatch m, int lane, int index, ArenaMatch.Stance stance) {
        action(m, DEPLOY, lane, -1, index, stance);
    }
    private static void end(ArenaMatch m) { action(m, END_TURN, -1, -1, -1, STRIKE); }

    @Test void everyDesignHasValidIdentityAndIndependentEnergyBudget() {
        assertEquals(76, MonsterDesign.inventory().size());
        assertEquals(24, ArenaTactic.values().length);
        var effects = EnumSet.noneOf(MonsterDesign.Effect.class);
        for (int i = 0; i < 76; i++) {
            var d = MonsterDesign.inventory().get(i);
            assertEquals(i, d.artIndex());
            var card = design(i, "Ember");
            assertEquals(d.attack(), card.getAttack());
            assertEquals(d.defense(), card.getDefense());
            assertEquals(d.effect(), card.getEffect());
            assertEquals(d.effect() == MonsterDesign.Effect.NONE, card.getEffectText().isBlank());
            assertTrue(card.getTributeCount() >= 0 && card.getTributeCount() <= 2);
            assertTrue(d.attack() % 50 == 0 && d.defense() % 50 == 0);
            effects.add(d.effect());
        }
        assertTrue(effects.size() >= 19);
    }

    @Test void matchingFieldCreatesLiveBondAndBastionNotPreviousCardGhosts() {
        Card guard = design(54, "Ironwood");
        var m = game(List.of(guard, design(55, "Ironwood"), design(51,"Ironwood"), design(9,"Ember")),
            custom("Enemy", "Ember", 100, 100));
        deploy(m, 0, 0, GUARD);
        assertEquals(guard.getDefense()+250, m.view().lanes().get(0).player().defense());
        deploy(m, 1, 0, GUARD);
        assertEquals(guard.getDefense()+250+guard.getEffectStrength(), m.view().lanes().get(0).player().defense());
        deploy(m, 2, 0, STRIKE);
        assertEquals(design(51,"Ironwood").getAttack()+100+design(51,"Ironwood").getEffectStrength(), m.view().lanes().get(2).player().attack());
        action(m, UNDO, -1,-1,-1,STRIKE);
        action(m, UNDO, -1,-1,-1,STRIKE);
        assertEquals(guard.getDefense()+250, m.view().lanes().get(0).player().defense());
    }

    @Test void channelNeedsAnAllyCannotDrawTwiceAndCannotUndoRevealedCards() {
        var m = game(List.of(design(22,"Tide"), design(24,"Tide"), design(21,"Tide"), design(26,"Tide")),
            custom("Enemy","Ember", 100,100));
        deploy(m,0,0,GUARD);
        int deck = m.view().playerDeck();
        deploy(m,1,0,GUARD);
        assertEquals(deck-1,m.view().playerDeck());
        assertTrue(m.view().events().stream().anyMatch(e -> e.type().equals("DRAW")));
        assertFalse(m.view().canUndo());
        deploy(m,2,0,GUARD);
        assertEquals(deck-1,m.view().playerDeck());
    }

    @Test void refundIsBoundedAndUndoRestoresItsUse() {
        var m = game(List.of(design(55,"Ironwood"), design(56,"Ironwood"), design(56,"Ironwood"), design(52,"Ironwood")),
            custom("Enemy","Ember", 100,100));
        deploy(m,0,0,GUARD);
        int energy = m.view().energy();
        deploy(m,1,0,GUARD);
        assertEquals(energy,m.view().energy());
        action(m,UNDO,-1,-1,-1,STRIKE);
        assertEquals(energy,m.view().energy());
        deploy(m,1,0,GUARD);
        assertEquals(energy,m.view().energy());
        deploy(m,2,0,GUARD);
        assertEquals(energy-1,m.view().energy());
    }

    @Test void piercingAndOverheatAreReflectedInTheServerPreview() {
        var m = game(List.of(design(32,"Tide"),design(14,"Ember"),design(22,"Tide"),design(26,"Tide")),
            custom("Wall","Ironwood",100,1300));
        deploy(m,0,0,STRIKE);
        end(m);
        var attack = m.view().previews().stream().filter(p -> p.lane()==0 && p.opposingStat().equals("DEF")).findFirst().orElseThrow();
        assertTrue(attack.targetFalls());
        assertEquals(350, attack.damageToDefender());
        int hp=m.view().rivalCore();
        action(m,ArenaMatch.Action.STRIKE,attack.lane(),attack.target(),-1,STRIKE);
        assertEquals(hp-350,m.view().rivalCore());
        // Overheat sacrifices core health, even when it breaks a Guard without incoming combat damage.
        var over = game(List.of(design(14,"Ember"),design(9,"Ember"),design(7,"Ember"),design(8,"Ember")),
            custom("Wall","Ironwood",100,1300));
        deploy(over,0,0,STRIKE);
        end(over);
        var hot=over.view().previews().stream().filter(p -> p.lane()==0 && p.opposingStat().equals("DEF")).findFirst().orElseThrow();
        assertEquals(200,hot.damageToAttacker());
        action(over,ArenaMatch.Action.STRIKE,hot.lane(),hot.target(),-1,STRIKE);
        assertEquals(5800,over.view().playerCore());
    }

    @Test void tidalInsightRewardsActualTideSetupAndConsumesEnergy() {
        var m = game(List.of(design(22,"Tide"),Card.support(ArenaTactic.TIDAL_INSIGHT), design(26,"Tide"),design(24,"Tide")),
            custom("Enemy","Ember",100,100));
        deploy(m,0,0,GUARD);
        int deck=m.view().playerDeck(), hand=m.view().hand().size();
        action(m,TACTIC,0,-1,0,STRIKE);
        assertEquals(deck-2,m.view().playerDeck());
        assertEquals(hand+1,m.view().hand().size());
        assertEquals(0,m.view().energy());
        assertFalse(m.view().canUndo());
    }

    @Test void preparedSupportBuffChangesImmediatelyWhenMagicIsConsumed() {
        var m = game(List.of(design(40,"Hollow"),Card.support(ArenaTactic.WAR_CHANT),design(38,"Hollow"),design(41,"Hollow")),
            custom("Enemy","Ember",100,100));
        deploy(m,0,0,STRIKE);
        assertEquals(950,m.view().lanes().get(0).player().attack());
        action(m,TACTIC,0,-1,0,STRIKE);
        assertEquals(1350,m.view().lanes().get(0).player().attack());
        end(m);
        var attack=m.view().previews().stream().filter(p->p.lane()==0).findFirst().orElseThrow();
        assertTrue(attack.modifiers().contains("War Chant: +350 ATK"));
        action(m,ArenaMatch.Action.STRIKE,attack.lane(),attack.target(),-1,STRIKE);
        assertEquals(950,m.view().lanes().get(0).player().attack());
    }

    @Test void reclaimReturnsDifferentPreviouslyFallenMatchingMonster() {
        Card scout = design(38,"Hollow"), engine=design(36,"Hollow");
        var m = game(List.of(scout,engine,design(41,"Hollow"),design(39,"Hollow")),
            custom("Brawler","Ember",1800,100));
        deploy(m,0,0,STRIKE);
        deploy(m,1,0,STRIKE);
        end(m);
        var a=m.view().previews().stream().filter(p->p.lane()==0 && p.sourceFalls()).findFirst().orElseThrow();
        action(m,ArenaMatch.Action.STRIKE,a.lane(),a.target(),-1,STRIKE);
        assertTrue(m.view().hand().stream().noneMatch(c->c==scout));
        var b=m.view().previews().stream().filter(p->p.lane()==1 && p.sourceFalls()).findFirst().orElseThrow();
        action(m,ArenaMatch.Action.STRIKE,b.lane(),b.target(),-1,STRIKE);
        assertTrue(m.view().hand().contains(scout));
        assertFalse(m.view().hand().contains(engine));
        assertEquals(1,m.view().playerDiscard());
    }
    @Test void withdrawalCostsEnergyIsReversibleAndNeverTriggersDestruction() {
        var m=game(List.of(design(8,"Ember"),design(9,"Ember"),design(7,"Ember"),design(10,"Ember")),
            custom("Enemy","Ember",100,100));
        deploy(m,0,0,STRIKE);
        assertThrows(IllegalArgumentException.class,()->action(m,ArenaMatch.Action.RETREAT,0,-1,-1,STRIKE));
        end(m);
        int hp=m.view().rivalCore(), energy=m.view().energy(), discard=m.view().playerDiscard();
        action(m,ArenaMatch.Action.RETREAT,0,-1,-1,STRIKE);
        assertNull(m.view().lanes().get(0).player());
        assertEquals(energy-1,m.view().energy());
        assertEquals(discard+1,m.view().playerDiscard());
        assertEquals(hp,m.view().rivalCore());
        assertFalse(m.view().canRetreat());
        action(m,UNDO,-1,-1,-1,STRIKE);
        assertEquals(energy,m.view().energy());
        assertEquals(discard,m.view().playerDiscard());
        assertTrue(m.view().canRetreat());
        assertNotNull(m.view().lanes().get(0).player());
    }

    @Test void recallReturnsOnlyEligibleOpponentWithMatchingAllyAndHandSpace() {
        var m=game(List.of(design(22,"Tide"),design(25,"Tide"),design(25,"Tide"),design(26,"Tide")),
            custom("Enemy","Ember",650,500));
        deploy(m,0,0,GUARD);
        end(m);
        int original=(int)m.view().lanes().stream().filter(l->l.rival()!=null).count();
        int hand=m.view().rivalHand(), discard=m.view().rivalDiscard();
        deploy(m,1,0,GUARD);
        assertEquals(original-1,m.view().lanes().stream().filter(l->l.rival()!=null).count());
        assertEquals(hand+1,m.view().rivalHand());
        assertEquals(discard,m.view().rivalDiscard());
        assertFalse(m.view().canUndo());
        deploy(m,2,0,GUARD);
        assertEquals(original-1,m.view().lanes().stream().filter(l->l.rival()!=null).count());
    }

    @Test void backlashPreviewIncludesDamageWhenItsAttackerIsDestroyed() {
        var m=game(List.of(design(8,"Ember"),design(9,"Ember"),design(7,"Ember"),design(10,"Ember")),
            custom("Brawler","Ember",1700,100));
        deploy(m,0,0,STRIKE);
        end(m);
        var p=m.view().previews().stream().filter(a->a.lane()==0&&a.sourceFalls()).findFirst().orElseThrow();
        assertEquals(350,p.damageToDefender());
        int hp=m.view().rivalCore();
        action(m,ArenaMatch.Action.STRIKE,p.lane(),p.target(),-1,STRIKE);
        assertEquals(hp-350,m.view().rivalCore());
        assertTrue(m.view().events().stream().anyMatch(e->e.message().contains("Backlash")));
    }

    @Test void commonSpellAndTrapHaveDistinctRulesAndRarityDoesNotChangeCost() {
        assertEquals(450,ArenaTactic.WAR_CHANT.power(true));
        assertEquals(350,ArenaTactic.WAR_CHANT.power(false));
        assertEquals(400,ArenaTactic.THORN_REBUKE.getPower());
        assertEquals(350,ArenaTactic.THORN_REBUKE.getSynergyPower());
        var common=custom("Common","Tide",1300,400);
        var rare=Card.custom("Rare","Tide",Rarity.ASTRAL_RARE,1300,400,"Test",6);
        assertEquals(common.getArenaEnergyCost(),rare.getArenaEnergyCost());
    }

    @Test void affordableRareHunterCountersHigherLevelMonstersWithoutAnUnconditionalBoost() {
        Card hunter=design(29,"Tide");
        var m=game(List.of(hunter,design(22,"Tide"),design(23,"Tide"),design(24,"Tide")),
            custom("Expensive boss","Ember",2100,2000));
        deploy(m,0,0,STRIKE);
        assertEquals(1650,m.view().lanes().get(0).player().attack());
        end(m);
        var p=m.view().previews().stream().filter(a->a.lane()==0&&a.opposingStat().equals("ATK")).findFirst().orElseThrow();
        assertEquals(2250,p.attack());
        assertTrue(p.targetFalls());
        assertFalse(p.sourceFalls());
        assertEquals(3,design(70,"Ember").getArenaEnergyCost());
        assertEquals(Rarity.RARE,design(70,"Ember").getRarity());
    }

}
