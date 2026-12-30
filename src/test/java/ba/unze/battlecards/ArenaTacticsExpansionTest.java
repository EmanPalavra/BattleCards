package ba.unze.battlecards;

import ba.unze.battlecards.config.ArenaRules;
import ba.unze.battlecards.model.*;
import ba.unze.battlecards.service.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import static ba.unze.battlecards.service.ArenaMatch.Action.*;
import static ba.unze.battlecards.service.ArenaMatch.Stance.*;
import static org.junit.jupiter.api.Assertions.*;

class ArenaTacticsExpansionTest {
    private static Card monster(int i, String element) {
        var d = MonsterDesign.inventory().get(i);
        return new Card(d.name(), element, CardDesign.of(i).rarity(), d.attack(), d.defense(), "Test", i);
    }
    private static Random ordered() {
        return new Random(0) { @Override public int nextInt(int bound) { return bound - 1; } };
    }
    private static ArenaMatch match(List<Card> own, List<Card> rival) {
        return new ArenaMatch(1,"Full",own,"Rival",rival,ArenaDifficulty.HARD,ArenaRules.legacyDefaults(),ordered());
    }
    private static void act(ArenaMatch m, ArenaMatch.Action a, int lane, int target, int index) {
        var v=m.view(); m.act(v.matchId(),v.revision(),a,lane,target,index,GUARD);
    }
    @Test void openingRedrawThenExchangeConserveCardsAndConsumeOpportunity() {
        var own=Collections.nCopies(30,monster(22,"Tide"));
        var m=match(own,own);
        assertEquals(26,m.view().playerDeck());
        assertTrue(m.view().canRedraw());
        act(m,REDRAW,-1,-1,-1);
        assertEquals(4,m.view().hand().size());
        assertEquals(26,m.view().playerDeck());
        assertFalse(m.view().canRedraw());
        assertThrows(IllegalArgumentException.class,()->act(m,REDRAW,-1,-1,-1));
        act(m,CYCLE,-1,-1,0);
        assertEquals(25,m.view().playerDeck());
        assertEquals(4,m.view().hand().size());
        assertEquals(1,m.view().playerDiscard());
        assertEquals(2,m.view().energy());
        assertFalse(m.view().canCycle());
        assertFalse(m.view().canUndo());
        assertThrows(IllegalArgumentException.class,()->act(m,CYCLE,-1,-1,0));
        act(m,END_TURN,-1,-1,-1);
        assertTrue(m.view().canCycle());
        assertTrue(m.view().events().stream().anyMatch(e->e.type().equals("DRAW") && e.side().equals("RIVAL")));
    }

    @Test void trapMayBeHeldAndRearmedAndUndoRestoresMode() {
        var trap=Card.support(ArenaTactic.MIRROR_WARD);
        var enemy=monster(22,"Tide");
        var own=new ArrayList<Card>(List.of(trap,enemy,enemy,enemy));
        own.addAll(Collections.nCopies(6,enemy));
        var m=match(own,Collections.nCopies(10,enemy));
        act(m,TACTIC,1,-1,0);
        assertTrue(m.view().playerSupport().get(1).armed());
        act(m,TRAP_MODE,1,-1,-1);
        assertFalse(m.view().playerSupport().get(1).armed());
        act(m,UNDO,-1,-1,-1);
        assertTrue(m.view().playerSupport().get(1).armed());
        act(m,TRAP_MODE,1,-1,-1);
        act(m,END_TURN,-1,-1,-1);
        act(m,END_TURN,-1,-1,-1);
        assertTrue(m.view().isActive());
        assertFalse(m.view().playerSupport().get(1).isEmpty());
        assertFalse(m.view().events().stream().anyMatch(e->e.type().equals("TRAP_TRIGGER")));
        act(m,TRAP_MODE,1,-1,-1);
        act(m,END_TURN,-1,-1,-1);
        assertTrue(m.view().playerSupport().get(1).isEmpty());
        assertTrue(m.view().events().stream().anyMatch(e->e.type().equals("TRAP_TRIGGER")));
    }

    @Test void pulseDestroysSetTrapWithoutRevealingBeforeResolution() {
        Card pulse=Card.support(ArenaTactic.EMBER_PULSE), creature=monster(22,"Tide");
        var own=new ArrayList<Card>(List.of(creature,pulse,creature,creature));
        own.addAll(Collections.nCopies(6,creature));
        var enemy=new ArrayList<Card>(List.of(creature,Card.support(ArenaTactic.AEGIS_SEAL),creature,creature));
        enemy.addAll(Collections.nCopies(6,creature));
        var m=match(own,enemy);
        act(m,DEPLOY,0,-1,0);
        act(m,END_TURN,-1,-1,-1);
        var hidden=m.view().rivalSupport().stream().filter(ArenaMatch.SupportView::hidden).findFirst().orElseThrow();
        assertNull(hidden.card());
        assertFalse(hidden.armed());
        int index=m.view().hand().indexOf(pulse);
        long revision=m.view().revision();
        int empty=m.view().rivalSupport().stream().filter(ArenaMatch.SupportView::isEmpty).findFirst().orElseThrow().index();
        assertThrows(IllegalArgumentException.class,()->act(m,TACTIC,0,empty,index));
        assertEquals(revision,m.view().revision());
        act(m,TACTIC,0,hidden.index(),index);
        assertTrue(m.view().rivalSupport().get(hidden.index()).isEmpty());
        assertTrue(m.view().events().stream().anyMatch(e->e.type().equals("SUPPORT_BREAK") && e.cardName().equals("Aegis Seal")));
        assertFalse(m.view().events().stream().anyMatch(e->e.type().equals("TRAP_TRIGGER")));
    }

    @Test void searchFindsMatchingLowLevelMonsterAndSharesDrawLimit() {
        Card ally=monster(22,"Tide"), search=monster(21,"Tide"), channel=monster(24,"Tide"), wanted=monster(24,"Tide");
        var own=List.of(ally,search,channel,ally,monster(6,"Ember"),wanted,ally,ally);
        var m=match(own,Collections.nCopies(8,ally));
        act(m,DEPLOY,0,-1,0);
        int deck=m.view().playerDeck();
        act(m,DEPLOY,1,-1,0);
        assertTrue(m.view().hand().contains(wanted));
        assertEquals(deck-1,m.view().playerDeck());
        assertFalse(m.view().canUndo());
        act(m,DEPLOY,2,-1,0);
        assertEquals(deck-1,m.view().playerDeck());
    }

    @Test void tidalInsightSharesBonusLimitWithChannelAndCannotRepeatInTurn() {
        Card ally=monster(22,"Tide"), channel=monster(24,"Tide"), insight=Card.support(ArenaTactic.TIDAL_INSIGHT);
        var own=new ArrayList<Card>(List.of(ally,channel,insight,insight));
        own.addAll(Collections.nCopies(10,ally));
        var m=match(own,Collections.nCopies(14,ally));
        act(m,DEPLOY,0,-1,0);
        act(m,DEPLOY,1,-1,0);
        int deck=m.view().playerDeck();
        act(m,TACTIC,0,-1,0);
        assertEquals(deck-1,m.view().playerDeck()); // Channel already drew the extra card.
        assertThrows(IllegalArgumentException.class,()->act(m,TACTIC,1,-1,0));
        act(m,END_TURN,-1,-1,-1);
        deck=m.view().playerDeck();
        act(m,TACTIC,0,-1,0);
        assertEquals(deck-2,m.view().playerDeck());
    }

    @Test void salvageRecoversMatchingSpentTrapWhenMonsterFalls() {
        Card salvage=monster(72,"Hollow"), trap=Card.support(ArenaTactic.AEGIS_SEAL), reserve=monster(38,"Hollow");
        var own=new ArrayList<Card>(List.of(trap,salvage,reserve,reserve));
        own.addAll(Collections.nCopies(8,reserve));
        var enemy=monster(19,"Ember");
        var m=match(own,Collections.nCopies(12,enemy));
        act(m,CYCLE,-1,-1,0);
        assertEquals(1,m.view().playerDiscard());
        act(m,DEPLOY,0,-1,0);
        act(m,END_TURN,-1,-1,-1);
        act(m,END_TURN,-1,-1,-1);
        assertNull(m.view().lanes().get(0).player());
        assertTrue(m.view().hand().contains(trap));
        assertTrue(m.view().events().stream().anyMatch(e->e.type().equals("EFFECT") && e.message().contains("recovers Aegis Seal")));
    }

    @Test void rivalDecksAreSizeMatchedAndHaveStableRatiosForEveryFaction() {
        var cards=new ArrayList<Card>();
        for(int i=6;i<76;i++){
            String element=(i<=20||i==66||i==70||i==74)?"Ember":
                (i<=35||i==67||i==71||i==75)?"Tide":
                (i<=50||i==69||i==72)?"Hollow":"Ironwood";
            cards.add(monster(i,element));
        }
        for(var tactic:ArenaTactic.values())cards.add(Card.support(tactic));
        for(String element:List.of("ember","tide","hollow","ironwood")) {
            for(int size:List.of(6,16,20,25,30)){
                var deck=RivalDeckBuilder.build(cards,element,size,new Random(7));
                assertEquals(size,deck.size());
                assertTrue(deck.stream().filter(c->!c.isSupport()).count()>=DeckService.minimumMonsters(size));
                assertTrue(deck.stream().allMatch(c->c.isSupport()||c.getElementFamilyKey().equals(element)));
                assertTrue(deck.stream().allMatch(c->Collections.frequency(deck,c)<=3));
                if(size>=20){
                    assertTrue(deck.stream().anyMatch(c->c.isSupport()&&c.getTactic().getKind()==ArenaTactic.Kind.TRAP));
                    assertTrue(deck.stream().anyMatch(c->c.isSupport()&&c.getTactic().getKind()==ArenaTactic.Kind.MAGIC));
                    assertTrue(deck.stream().filter(c->!c.isSupport()&&c.getArenaEnergyCost()<=2).count()>=size/2);
                }
            }
        }
    }
}
