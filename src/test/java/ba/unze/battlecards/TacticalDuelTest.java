package ba.unze.battlecards;

import ba.unze.battlecards.config.ArenaRules;
import ba.unze.battlecards.model.*;
import ba.unze.battlecards.service.ArenaMatch;
import org.junit.jupiter.api.Test;
import java.util.*;

import static ba.unze.battlecards.service.ArenaMatch.Action.*;
import static org.junit.jupiter.api.Assertions.*;

class TacticalDuelTest {
    private static final ArenaMatch.Stance ATK = ArenaMatch.Stance.STRIKE;
    private static final ArenaMatch.Stance DEF = ArenaMatch.Stance.GUARD;

    private static Card monster(int id, String element) {
        var d = MonsterDesign.inventory().get(id);
        return new Card(d.name(), element, CardDesign.of(id).rarity(), d.attack(), d.defense(), "test", id);
    }
    private static Card custom(String name, String element, int atk, int def) {
        return Card.custom(name, element, Rarity.COMMON, atk, def, "test", 6);
    }
    private static Card spell(ArenaTactic t) { return Card.support(t); }
    private static Card wall() { return custom("Training wall", "Ironwood", 50, 400); }
    private static ArenaMatch duel(List<Card> hand, List<Card> rivalCards) {
        var a = new ArrayList<>(hand); var b = new ArrayList<>(rivalCards);
        while (a.size() < 20) a.add(wall());
        while (b.size() < 20) b.add(rivalCards.getLast());
        return new ArenaMatch(1, "Tactical", a, "Rival", b, ArenaDifficulty.HARD, ArenaRules.defaults(),
            new Random(3) { @Override public int nextInt(int bound) { return bound - 1; } });
    }
    private static int index(ArenaMatch m, Card c) {
        int i = m.view().hand().indexOf(c); assertTrue(i >= 0, c.getName()); return i;
    }
    private static void act(ArenaMatch m, ArenaMatch.Action action, int lane, int target, int handIndex, ArenaMatch.Stance stance) {
        var v = m.view(); m.act(v.matchId(), v.revision(), action, lane, target, handIndex, stance);
    }
    private static void summon(ArenaMatch m, Card c, int lane, int mask, ArenaMatch.Stance stance) {
        act(m, DEPLOY, lane, mask, index(m,c), stance);
    }
    private static void play(ArenaMatch m, Card c, int slot, int target) { act(m, TACTIC, slot, target, index(m,c), ATK); }
    private static void end(ArenaMatch m) { act(m, END_TURN, -1, -1, -1, ATK); }
    private static boolean event(ArenaMatch m, String type, String card) {
        return m.view().events().stream().anyMatch(e -> e.type().equals(type) && e.cardName().equals(card));
    }
    private static int total(ArenaMatch.View v, boolean own) {
        return (own ? v.playerDeck()+v.hand().size()+v.playerDiscard() : v.rivalDeck()+v.rivalHand()+v.rivalDiscard())
            + (int)v.lanes().stream().filter(l -> (own ? l.player() : l.rival()) != null).count()
            + (int)(own ? v.playerSupport() : v.rivalSupport()).stream().filter(s -> !s.isEmpty()).count();
    }

    @Test void fortifyRequiresOtherDefenseTargetPaysCostAndExhaustsSource() {
        Card fortifier = monster(13,"Ember"), ally = monster(15,"Ember");
        var m = duel(List.of(fortifier,ally,ally,ally),List.of(wall()));
        summon(m,fortifier,0,0,DEF);
        assertFalse(m.view().abilities().getFirst().isPlayable());
        end(m);
        summon(m,ally,1,0,DEF);
        var ability = m.view().abilities().getFirst();
        assertTrue(ability.isPlayable());
        assertEquals(1,ability.targets().getFirst().value());
        int hp = m.view().playerCore(), def = m.view().lanes().get(1).player().defense();
        assertThrows(IllegalArgumentException.class,()->act(m,ACTIVATE,0,0,-1,DEF));
        assertEquals(hp,m.view().playerCore());
        act(m,ACTIVATE,0,1,-1,DEF);
        assertEquals(hp-250,m.view().playerCore());
        assertEquals(def+450,m.view().lanes().get(1).player().defense());
        assertFalse(m.view().lanes().get(0).player().ready());
        assertFalse(m.view().canUndo());
        assertThrows(IllegalArgumentException.class,()->act(m,ACTIVATE,0,1,-1,DEF));
    }

    @Test void hexNegatesAnEligibleEffectAndRejectsEmptyZone() {
        Card hex = monster(37,"Hollow"), foe = monster(15,"Ember");
        var m = duel(List.of(hex,hex,hex,hex),List.of(foe));
        end(m);
        summon(m,hex,0,0,DEF);
        var ability = m.view().abilities().getFirst();
        int target = ability.targets().getFirst().value();
        assertThrows(IllegalArgumentException.class,()->act(m,ACTIVATE,0,(target+1)%3,-1,DEF));
        int hp = m.view().playerCore();
        act(m,ACTIVATE,0,target,-1,DEF);
        assertEquals(hp-300,m.view().playerCore());
        assertTrue(m.view().lanes().get(target).rival().modifiers().stream().anyMatch(s->s.contains("sealed")));
        assertFalse(m.view().abilities().getFirst().isPlayable());
    }

    @Test void tributeOfferingDrawsAndCannotRewindHiddenInformation() {
        Card offering = monster(23,"Tide"), boss = monster(33,"Tide");
        var m = duel(List.of(offering,boss,offering,offering),List.of(wall()));
        summon(m,offering,0,0,DEF); end(m);
        int deck = m.view().playerDeck();
        summon(m,boss,0,1,DEF);
        assertEquals(deck-1,m.view().playerDeck());
        assertFalse(m.view().canUndo());
        assertEquals(20,total(m.view(),true));
    }

    @Test void currentCompassPresentsSortedOwnDeckChoicesAndValidatesSelection() {
        Card compass = spell(ArenaTactic.CURRENT_COMPASS), a = monster(23,"Tide"), b = monster(37,"Hollow");
        var m = duel(List.of(compass,wall(),wall(),wall(),a,b),List.of(wall()));
        var choice = m.view().tactics().getFirst();
        assertTrue(choice.playable());
        int selected = choice.choices().stream().filter(c->c.label().startsWith(b.getName())).findFirst().orElseThrow().value();
        assertThrows(IllegalArgumentException.class,()->play(m,compass,0,100));
        assertFalse(m.view().hand().contains(b));
        play(m,compass,0,selected);
        assertTrue(m.view().hand().contains(b));
        assertFalse(m.view().hand().contains(a));
        assertFalse(m.view().canUndo());
        assertEquals(20,total(m.view(),true));
    }

    @Test void focusSharesTheBonusDrawAllowanceAndDoesNotGrantAnotherActivation() {
        Card focus = monster(30,"Tide"), ally = monster(22,"Tide"), compass = spell(ArenaTactic.CURRENT_COMPASS);
        var m = duel(List.of(focus,ally,compass,ally,ally),List.of(wall()));
        summon(m,focus,0,0,DEF); summon(m,ally,1,0,DEF);
        int deck = m.view().playerDeck(), hp = m.view().playerCore();
        act(m,ACTIVATE,0,-1,-1,DEF);
        assertEquals(deck-1,m.view().playerDeck());
        assertEquals(hp-400,m.view().playerCore());
        assertFalse(m.view().tactics().stream().filter(t->t.card()==compass).findFirst().orElseThrow().playable());
        assertFalse(m.view().abilities().getFirst().isPlayable());
    }

    @Test void pinChangesEnemyPositionButCannotTargetASecondTime() {
        Card pin=monster(31,"Tide"), foe=custom("Raider","Ember",1700,200);
        var m=duel(List.of(pin,pin,pin,pin),List.of(foe));
        end(m); summon(m,pin,0,0,DEF);
        var ability=m.view().abilities().getFirst();
        int target=ability.targets().getFirst().value();
        act(m,ACTIVATE,0,target,-1,DEF);
        assertEquals(DEF,m.view().lanes().get(target).rival().stance());
        assertFalse(m.view().abilities().getFirst().isPlayable());
    }

    @Test void ashenAmbushDestroysSurvivingAttackerAfterBattleWithoutRevealingItInPreview() {
        Card weak=wall(), trap=spell(ArenaTactic.ASHEN_AMBUSH), foe=custom("Raider","Ember",1700,200);
        var m=duel(List.of(weak,trap,weak,weak),List.of(foe));
        summon(m,weak,0,0,DEF); play(m,trap,0,-1); end(m);
        assertTrue(event(m,"TRAP_TRIGGER",trap.getName()));
        assertNull(m.view().lanes().get(0).player());
        assertTrue(m.view().isRivalFieldEmpty());
        assertEquals(20,total(m.view(),true)); assertEquals(20,total(m.view(),false));
    }

    @Test void cryptReversalProtectsFromDestructionButNotDamage() {
        Card weak=wall(), trap=spell(ArenaTactic.CRYPT_REVERSAL), foe=custom("Raider","Ember",1700,200);
        var m=duel(List.of(weak,trap,weak,weak),List.of(foe));
        summon(m,weak,0,0,ATK); play(m,trap,0,-1); end(m);
        assertTrue(event(m,"TRAP_TRIGGER",trap.getName()));
        assertNotNull(m.view().lanes().get(0).player());
        assertEquals(6000-(1700-weak.getAttack()),m.view().playerCore());
        assertEquals(20,total(m.view(),true));
    }

    @Test void scourDestroysASetSupportWithoutExposingItsIdentityBeforeActivation() {
        Card starter=monster(47,"Hollow"), scour=monster(42,"Hollow"), trap=spell(ArenaTactic.SNARE_RUNE);
        var m=duel(List.of(starter,scour,starter,starter),List.of(trap,wall(),wall(),wall()));
        summon(m,starter,0,0,DEF); end(m);
        assertTrue(m.view().rivalSupport().stream().anyMatch(ArenaMatch.SupportView::hidden));
        summon(m,scour,1,0,DEF);
        var ability=m.view().abilities().stream().filter(a->a.lane()==1).findFirst().orElseThrow();
        var target=ability.targets().getFirst();
        assertTrue(target.label().contains("Set card")); assertFalse(target.label().contains(trap.getName()));
        int hp=m.view().playerCore();
        act(m,ACTIVATE,1,target.value(),-1,DEF);
        assertEquals(hp-350,m.view().playerCore());
        assertTrue(m.view().rivalSupport().get(target.value()).isEmpty());
        assertFalse(event(m,"TRAP_TRIGGER",trap.getName()));
        assertEquals(20,total(m.view(),false));
    }

    @Test void standardSummonIsFreeButOncePerTurnAndOpeningCannotAttack() {
        Card a = monster(15,"Ember"), b = monster(10,"Ember");
        var m = duel(List.of(a,b,b,b),List.of(wall()));
        assertEquals(0,m.view().energy());
        summon(m,a,0,0,ATK);
        assertFalse(m.view().normalAvailable());
        assertEquals(a.getAttack(),m.view().lanes().get(0).player().attack());
        assertTrue(m.view().lanes().get(0).player().ready());
        assertTrue(m.view().previews().isEmpty());
        assertThrows(IllegalArgumentException.class,()->summon(m,b,1,0,DEF));
        assertThrows(IllegalArgumentException.class,()->act(m,SWITCH,0,-1,-1,DEF));
        act(m,UNDO,-1,-1,-1,ATK);
        assertTrue(m.view().normalAvailable());
        assertEquals(4,m.view().hand().size());
        summon(m,b,0,0,DEF);
        assertEquals(b.getDefense(),m.view().lanes().get(0).player().defense());
        end(m);
        assertTrue(m.view().normalAvailable());
        assertEquals(20,total(m.view(),true)); assertEquals(20,total(m.view(),false));
    }

    @Test void oneTributeUsesChosenOccupiedZoneAndUndoRestoresIt() {
        Card starter = monster(15,"Ember"), boss = monster(19,"Ember");
        var m = duel(List.of(starter,boss,starter,starter),List.of(wall()));
        assertThrows(IllegalArgumentException.class,()->summon(m,boss,0,0,ATK));
        summon(m,starter,1,0,DEF); end(m);
        assertThrows(IllegalArgumentException.class,()->summon(m,boss,0,1,ATK));
        summon(m,boss,1,2,ATK);
        assertEquals(boss,m.view().lanes().get(1).player().card());
        assertEquals(1,m.view().playerDiscard());
        assertTrue(event(m,"RETREAT",starter.getName()));
        act(m,UNDO,-1,-1,-1,ATK);
        assertEquals(starter,m.view().lanes().get(1).player().card());
        assertEquals(0,m.view().playerDiscard());
        assertTrue(m.view().normalAvailable());
    }

    @Test void twoTributeBossRequiresExactlyTwoRealMonsters() {
        Card starter = monster(28,"Tide"), familiar = monster(22,"Tide"), boss = monster(34,"Tide");
        var m = duel(List.of(starter,familiar,boss,starter),List.of(wall()));
        summon(m,starter,0,0,ATK); summon(m,familiar,1,0,DEF); end(m);
        assertEquals(2,boss.getTributeCount());
        assertThrows(IllegalArgumentException.class,()->summon(m,boss,0,1,ATK));
        assertThrows(IllegalArgumentException.class,()->summon(m,boss,2,5,ATK));
        summon(m,boss,0,3,ATK);
        assertNull(m.view().lanes().get(1).player());
        assertEquals(boss,m.view().lanes().get(0).player().card());
        assertEquals(2,m.view().playerDiscard());
        assertEquals(20,total(m.view(),true));
    }

    @Test void familiarUsesSeparateSpecialSummonWindow() {
        Card starter = monster(28,"Tide"), familiar = monster(22,"Tide");
        var m = duel(List.of(starter,familiar,familiar,starter),List.of(wall()));
        summon(m,starter,0,0,ATK);
        var choice = m.view().summons().get(index(m,familiar));
        assertTrue(choice.special()); assertTrue(choice.playable());
        summon(m,familiar,1,0,DEF);
        assertFalse(m.view().normalAvailable()); assertFalse(m.view().specialAvailable());
        assertThrows(IllegalArgumentException.class,()->summon(m,familiar,2,0,DEF));
        act(m,UNDO,-1,-1,-1,ATK);
        assertTrue(m.view().specialAvailable()); assertFalse(m.view().normalAvailable());
    }

    @Test void matchingReinforcementUnlocksSpecialSummonWithoutEnergy() {
        Card starter = monster(59,"Ironwood"), engine = monster(56,"Ironwood"), ally = monster(53,"Ironwood");
        var m = duel(List.of(starter,engine,ally,ally),List.of(wall()));
        summon(m,starter,0,0,DEF); end(m);
        summon(m,engine,1,0,DEF);
        assertTrue(m.view().summons().get(index(m,ally)).special());
        summon(m,ally,2,0,ATK);
        assertFalse(m.view().specialAvailable());
        assertEquals(20,total(m.view(),true));
    }

    @Test void magicCostsHealthOrConditionsNotEnergyAndCannotRepeatIdentity() {
        Card a = monster(28,"Tide"), insight = spell(ArenaTactic.TIDAL_INSIGHT);
        var m = duel(List.of(a,insight,insight,a),List.of(wall()));
        summon(m,a,0,0,ATK);
        int deck = m.view().playerDeck();
        play(m,insight,0,-1);
        assertEquals(5300,m.view().playerCore());
        assertEquals(deck-2,m.view().playerDeck());
        assertThrows(IllegalArgumentException.class,()->play(m,insight,0,-1));
        assertFalse(m.view().canUndo());
        assertEquals(20,total(m.view(),true));
    }

    @Test void relayCanSearchAnyMagicOrTrapWithoutHiddenElementRestriction() {
        Card starter = monster(47,"Hollow"), relay = monster(38,"Hollow");
        Card neutralMagic = spell(ArenaTactic.WAR_CHANT);
        var m = duel(List.of(starter,relay,starter,starter,wall(),neutralMagic),List.of(wall()));
        summon(m,starter,0,0,DEF);
        end(m);
        assertFalse(m.view().hand().contains(neutralMagic));
        summon(m,relay,1,0,DEF);
        assertTrue(m.view().hand().contains(neutralMagic));
        assertFalse(m.view().canUndo());
        assertEquals(20,total(m.view(),true));
    }
    @Test void neutralSupportsRetainOnlyPrivateDeckThemeAndActivationType() {
        for (ArenaTactic tactic : ArenaTactic.values()) {
            Card c = Card.support(tactic);
            assertEquals("Neutral",c.getElement());
            assertEquals("neutral",c.getElementFamilyKey());
            assertNotEquals("neutral",c.getSupportThemeKey());
            assertFalse(c.getSummonLabel().contains("energy"));
        }
        assertEquals(70,MonsterDesign.inventory().stream().filter(d -> d.artIndex()>=6 && d.effect()!=MonsterDesign.Effect.NONE).count());
    }

    @Test void sealTargetsAChosenMonsterWithoutMatchingElementAtHpCost() {
        Card a = monster(16,"Ember"), veil = spell(ArenaTactic.VEIL_PACT);
        var m = duel(List.of(a,veil,a,a),List.of(monster(17,"Ember")));
        summon(m,a,0,0,DEF); end(m);
        int lane = m.view().lanes().stream().filter(l->l.rival()!=null).findFirst().orElseThrow().index();
        int hp = m.view().playerCore();
        assertThrows(IllegalArgumentException.class,()->play(m,veil,0,-2));
        play(m,veil,0,lane);
        var sealed = m.view().lanes().get(lane).rival();
        assertEquals(DEF,sealed.stance());
        assertTrue(sealed.modifiers().stream().anyMatch(x->x.contains("sealed")));
        assertEquals(hp-400,m.view().playerCore());
    }

    @Test void hiddenReactionInterruptsAnAttackAndForcesGuard() {
        Card ally = monster(22,"Tide"), trap = spell(ArenaTactic.RIPTIDE_BIND);
        Card foe = monster(32,"Tide");
        var m = duel(List.of(ally,trap,ally,ally),List.of(foe));
        summon(m,ally,0,0,DEF); play(m,trap,0,-1);
        int hp = m.view().playerCore();
        end(m);
        assertTrue(event(m,"TRAP_TRIGGER",trap.getName()));
        assertTrue(m.view().playerSupport().get(0).isEmpty());
        assertEquals(hp,m.view().playerCore());
        assertTrue(m.view().lanes().stream().anyMatch(l->l.rival()!=null && l.rival().stance()==DEF));
    }

    @Test void combatDestroyedRecruitSummonsDifferentLowLevelAllyFromDeck() {
        Card scout = monster(6,"Ember"), recruit = monster(9,"Ember");
        var foe = custom("Raider","Tide",1700,200);
        var m = duel(List.of(scout,scout,scout,scout,recruit),List.of(foe));
        summon(m,scout,0,0,DEF); end(m);
        assertEquals(recruit,m.view().lanes().get(0).player().card());
        assertTrue(event(m,"DEPLOY",recruit.getName()));
        assertEquals(20,total(m.view(),true));
    }
}
