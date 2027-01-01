package ba.unze.battlecards;

import ba.unze.battlecards.config.ArenaRules;
import ba.unze.battlecards.model.*;
import ba.unze.battlecards.service.*;
import org.junit.jupiter.api.Test;
import java.lang.reflect.*;
import java.util.*;
import java.util.stream.*;
import static ba.unze.battlecards.service.ArenaMatch.Action.*;
import static ba.unze.battlecards.service.ArenaMatch.Stance.STRIKE;
import static ba.unze.battlecards.service.ArenaMatch.Stance.GUARD;
import static org.junit.jupiter.api.Assertions.*;

class MajorExpansionTest {
    private static final List<String> ELEMENTS = List.of("Ember", "Ironwood", "Hollow", "Tide");
    private static final List<MonsterDesign> DESIGNS = MonsterDesign.majorExpansionInventory();

    private static Card card(int id) {
        var d = DESIGNS.get(id - 100);
        return new Card(d.name(), ELEMENTS.get((id - 100) / 10), CardDesign.of(id).rarity(),
            d.attack(), d.defense(), "Expansion monster", id);
    }
    private static Card custom(String name, String element, int atk, int def) {
        return Card.custom(name, element, Rarity.COMMON, atk, def, "Fixture", 6);
    }

    @Test void expansionHasFortyStableUniqueFullyDefinedMonsters() {
        assertEquals(40, DESIGNS.size());
        assertEquals(40, DESIGNS.stream().map(MonsterDesign::name).distinct().count());
        for (int i = 100; i <= 139; i++) {
            Card c = card(i);
            var d = DESIGNS.get(i-100);
            assertEquals(i, c.getDesignIndex());
            assertEquals(d.type().getLabel(), c.getCreatureType());
            assertEquals(d.level(), c.getLevel());
            assertTrue(c.isEffectMonster());
            assertFalse(c.getDetailedEffectText().isBlank());
            assertEquals("FE-II", c.getSetCode());
            assertEquals(c.getLevel() < 5 ? 0 : c.getLevel() < 7 ? 1 : 2, c.getTributeCount());
            int weight = PackCover.valueOf(c.getElement().toUpperCase(Locale.ROOT)).weight(c);
            assertEquals(c.getRarity()==Rarity.ULTIMATE_RARE ? 1 : c.getRarity()==Rarity.SECRET_RARE ? 2 : 4, weight);
            var effect = c.getEffect();
            c.update("Renamed "+i, c.getElement(), c.getRarity(), c.getAttack(), c.getDefense(), "Updated", 6);
            assertEquals(effect, c.getEffect());
            assertEquals(i, c.getDesignIndex());
            assertEquals(weight, PackCover.valueOf(c.getElement().toUpperCase(Locale.ROOT)).weight(c));
        }
        for (int g = 0; g < 4; g++) {
            var cards = IntStream.range(100 + g*10, 110 + g*10).mapToObj(MajorExpansionTest::card).toList();
            var counts = cards.stream().collect(Collectors.groupingBy(Card::getRarity, Collectors.counting()));
            assertEquals(Map.of(Rarity.COMMON, 4L, Rarity.RARE, 2L, Rarity.SUPER_RARE, 2L,
                Rarity.ULTRA_RARE, 1L, g == 3 ? Rarity.ULTIMATE_RARE : Rarity.SECRET_RARE, 1L), counts);
        }
    }

    @Test void expandedBoosterPoolsRemainCompleteAndGuaranteesUnchanged() {
        var original = new ArrayList<Card>();
        for (var d : MonsterDesign.inventory()) {
            if (d.artIndex() < 6) continue;
            int a = d.artIndex();
            String element = a <= 20 || a==66 || a==70 || a==74 ? "Ember"
                : a<=35 || a==67 || a==71 || a==75 ? "Tide" : a<=50 || a==69 || a==72 ? "Hollow" : "Ironwood";
            original.add(new Card(d.name(), element, CardDesign.of(a).rarity(), d.attack(), d.defense(), "", a));
        }
        for (var t : ArenaTactic.values()) original.add(Card.support(t));
        var all = new ArrayList<>(original);
        all.addAll(IntStream.rangeClosed(100,139).mapToObj(MajorExpansionTest::card).toList());
        var draw = new BoosterDraw("7000,1700,800,300,165,35");
        var seen = new HashSet<Integer>();
        for (var cover : PackCover.values()) {
            var before = draw.pool(cover, original);
            var after = draw.pool(cover, all);
            assertTrue(before.missingTiers(5).isEmpty());
            assertTrue(after.missingTiers(5).isEmpty());
            for (var e : before.getEntries()) assertTrue(after.getEntries().stream().anyMatch(n -> n.card()==e.card() && n.weight()==e.weight()));
            var rng = new Random(1000 + cover.ordinal());
            for(int i=0;i<50000;i++) {
                var pack=after.draw(rng,5);
                assertEquals(5,pack.size());
                assertTrue(pack.subList(0,4).stream().allMatch(c->c.getRarity()==Rarity.COMMON));
                assertNotEquals(Rarity.COMMON,pack.getLast().getRarity());
                for(var c:pack) if(c.getDesignIndex()!=null && c.getDesignIndex()>=100) seen.add(c.getDesignIndex());
            }
            for(var e:after.getEntries()) assertTrue(e.weight()>0);
        }
        assertEquals(40,seen.size(),"Every expansion monster is pulled from real weighted boosters");
    }

    private static ArenaMatch duel(Card... opening) {
        List<Card> own=new ArrayList<>(List.of(opening));
        while(own.size()<20)own.add(custom("Reserve","Ember",50,100));
        var enemy=Collections.nCopies(20,custom("Opponent","Ironwood",50,100));
        return new ArenaMatch(1,"Test expansion",own,"Rival",enemy,ArenaDifficulty.HARD,ArenaRules.defaults(),
            new Random(3){ @Override public int nextInt(int bound){return bound-1;} });
    }
    private static Field field(Class<?> clazz, String name) throws Exception { var f=clazz.getDeclaredField(name);f.setAccessible(true);return f; }
    private static Object side(ArenaMatch match, String name) throws Exception { return field(ArenaMatch.class,name).get(match); }
    private static Object unit(ArenaMatch m,String side,int lane,Card card,ArenaMatch.Stance stance) throws Exception {
        Object owner=side(m,side);
        Object[] units=(Object[])field(owner.getClass(),"field").get(owner);
        Class<?> type=units.getClass().getComponentType();
        var ctor=type.getDeclaredConstructor(Card.class,ArenaMatch.Stance.class);ctor.setAccessible(true);
        Object u=ctor.newInstance(card,stance);
        field(type,"ready").set(u,true);
        units[lane]=u; return u;
    }
    private static void set(Object o,String key,Object value) throws Exception { field(o.getClass(),key).set(o,value); }
    @SuppressWarnings("unchecked")
    private static List<Card> fallen(ArenaMatch m,String s) throws Exception {
        Object owner=side(m,s);return (List<Card>)field(owner.getClass(),"fallen").get(owner);
    }
    private static ArenaMatch.AttackPreview preview(ArenaMatch m,int lane,int target) throws Exception {
        Object p=side(m,"player"), r=side(m,"rival");
        Method method=ArenaMatch.class.getDeclaredMethod("preview",p.getClass(),r.getClass(),int.class,int.class);
        method.setAccessible(true);return (ArenaMatch.AttackPreview)method.invoke(m,p,r,lane,target);
    }
    private static void act(ArenaMatch m,ArenaMatch.Action action,int lane,int target,int index,ArenaMatch.Stance stance) {
        var v=m.view(); m.act(v.matchId(),v.revision(),action,lane,target,index,stance);
    }

    @Test void momentumRequiresRealSwitchIsUndoableAndConsumedByBattle() throws Exception {
        var m=duel(); Card viper=card(106);
        unit(m,"player",0,viper,GUARD);
        unit(m,"rival",0,custom("Target","Tide",100,700),GUARD);
        set(m,"round",2); set(side(m,"player"),"turns",2);
        assertEquals(viper.getAttack(),m.view().lanes().getFirst().player().attack());
        act(m,SWITCH,0,-1,-1,STRIKE);
        assertEquals(viper.getAttack()+350,preview(m,0,0).attack());
        assertThrows(IllegalArgumentException.class,()->act(m,SWITCH,0,-1,-1,GUARD));
        act(m,UNDO,-1,-1,-1,GUARD);
        assertEquals(viper.getAttack(),m.view().lanes().getFirst().player().attack());
        act(m,SWITCH,0,-1,-1,STRIKE);
        act(m,ArenaMatch.Action.STRIKE,0,0,-1,STRIKE);
        assertEquals(viper.getAttack(),m.view().lanes().getFirst().player().attack());
        assertFalse(m.view().lanes().getFirst().player().ready());
    }

    @Test void riptideAndTidalGuardReactToRealRepositioningNotSummon() throws Exception {
        var m=duel(); var eel=card(135); var pin=card(133); var jelly=card(134);
        unit(m,"player",0,eel,STRIKE);
        unit(m,"player",1,pin,GUARD);
        unit(m,"player",2,jelly,GUARD);
        unit(m,"rival",0,custom("Attacker","Ember",1200,200),STRIKE);
        set(m,"round",2); set(side(m,"player"),"turns",2);
        assertEquals(eel.getAttack(),preview(m,0,0).attack());
        assertEquals(jelly.getDefense(),m.view().lanes().get(2).player().defense());
        int hp=m.view().playerCore();
        act(m,ACTIVATE,1,0,-1,GUARD);
        assertEquals(hp-300,m.view().playerCore());
        assertEquals(DEFENSE(),m.view().lanes().getFirst().rival().stance());
        assertEquals(eel.getAttack()+300,preview(m,0,0).attack());
        assertThrows(IllegalArgumentException.class,()->act(m,ACTIVATE,1,0,-1,GUARD));
        act(m,SWITCH,0,-1,-1,GUARD);
        assertEquals(jelly.getDefense()+250,m.view().lanes().get(2).player().defense());
    }
    private static ArenaMatch.Stance DEFENSE(){return GUARD;}

    @Test void sparkRetaliatesOnlyOnBattleDestructionWithMatchingAlly() throws Exception {
        var m=duel(); var goblin=card(102);
        unit(m,"player",0,goblin,STRIKE);
        unit(m,"rival",0,custom("Stronger","Tide",1800,1000),STRIKE);
        set(m,"round",2); set(side(m,"player"),"turns",2);
        assertTrue(preview(m,0,0).sourceFalls());
        assertEquals(0,preview(m,0,0).damageToDefender());
        unit(m,"player",1,custom("Other","Tide",200,300),GUARD);
        assertEquals(0,preview(m,0,0).damageToDefender());
        unit(m,"player",1,custom("Ally","Ember",200,300),GUARD);
        assertEquals(250,preview(m,0,0).damageToDefender());
        int hp=m.view().rivalCore();
        act(m,ArenaMatch.Action.STRIKE,0,0,-1,STRIKE);
        assertEquals(hp-250,m.view().rivalCore());
        assertNull(m.view().lanes().getFirst().player());
    }

    @Test void graveHunterAndEffectHunterRespectTheirDistinctConditions() throws Exception {
        var m=duel();var pup=card(121);var mantis=card(126);
        unit(m,"player",0,pup,STRIKE); unit(m,"player",1,mantis,STRIKE);
        unit(m,"rival",0,custom("Normal","Tide",1300,1000),STRIKE);
        assertEquals(pup.getAttack(),m.view().lanes().getFirst().player().attack());
        fallen(m,"player").add(card(121));
        assertEquals(pup.getAttack(),m.view().lanes().getFirst().player().attack());
        fallen(m,"player").add(card(120));
        assertEquals(pup.getAttack()+200,m.view().lanes().getFirst().player().attack());
        assertEquals(mantis.getAttack(),preview(m,1,0).attack());
        unit(m,"rival",0,card(101),STRIKE);
        assertEquals(mantis.getAttack()+250,preview(m,1,0).attack());
    }

    @Test void punishRequiresUnresolvedWeakeningAndCannotStack() throws Exception {
        var m=duel(); var corsair=card(136);
        unit(m,"player",0,corsair,STRIKE);
        var target=unit(m,"rival",0,custom("Foe","Hollow",1600,800),GUARD);
        set(m,"round",2); set(side(m,"player"),"turns",2);
        assertEquals(corsair.getAttack(),preview(m,0,0).attack());
        set(target,"weaken",250);
        assertEquals(corsair.getAttack()+250,preview(m,0,0).attack());
        set(target,"weaken",650);
        assertEquals(corsair.getAttack()+250,preview(m,0,0).attack());
    }

    @Test void tributeRallyNeedsActualTributeAndSurvivingMatchingAlly() throws Exception {
        Card knight=card(108);
        for(boolean ally:List.of(false,true)){
            var m=duel(knight);
            unit(m,"player",0,card(101),GUARD);
            if(ally)unit(m,"player",1,card(102),GUARD);
            int index=m.view().hand().indexOf(knight);
            act(m,DEPLOY,0,1,index,STRIKE);
            assertEquals(knight.getAttack()+(ally?300:0),m.view().lanes().getFirst().player().attack());
            assertFalse(m.view().summons().stream().anyMatch(s->s.playable()&&!s.special()));
        }
    }

    @Test void aiUsesExpandedPoolAndRespectsDeckRules() {
        var all=IntStream.rangeClosed(100,139).mapToObj(MajorExpansionTest::card).collect(Collectors.toCollection(ArrayList::new));
        for(var tactic:ArenaTactic.values())all.add(Card.support(tactic));
        for(String element:ELEMENTS) {
            var deck=RivalDeckBuilder.build(all,element.toLowerCase(Locale.ROOT),20,new Random(17));
            assertEquals(20,deck.size());
            assertTrue(deck.stream().filter(c->!c.isSupport()).allMatch(c->c.getDesignIndex()>=100));
            assertTrue(deck.stream().collect(Collectors.groupingBy(c->c,Collectors.counting())).values().stream().allMatch(n->n<=3));
        }
    }
}

