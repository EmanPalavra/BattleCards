package ba.unze.battlecards;

import ba.unze.battlecards.config.ArenaRules;
import ba.unze.battlecards.model.*;
import ba.unze.battlecards.service.ArenaMatch;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import javax.imageio.ImageIO;
import java.io.IOException;
import java.util.*;
import static ba.unze.battlecards.service.ArenaMatch.Action.DEPLOY;
import static ba.unze.battlecards.service.ArenaMatch.Action.TACTIC;
import static ba.unze.battlecards.service.ArenaMatch.Action.END_TURN;
import static ba.unze.battlecards.service.ArenaMatch.Action.CYCLE;
import static ba.unze.battlecards.service.ArenaMatch.Action.UNDO;
import static ba.unze.battlecards.service.ArenaMatch.Stance.*;
import static org.junit.jupiter.api.Assertions.*;

class ArcaneExpansionTest {
    private static Card monster(int i, String element) {
        var d=MonsterDesign.inventory().get(i);
        return new Card(d.name(),element,CardDesign.of(i).rarity(),d.attack(),d.defense(),"Test",i);
    }
    private static Card support(ArenaTactic t) { return Card.support(t); }
    private static Card wall() { return Card.custom("Wall","Ironwood",Rarity.COMMON,100,1300,"Test",6); }
    private static ArenaMatch game(List<Card> own, List<Card> enemies) {
        var ordered=new Random(0) { @Override public int nextInt(int bound) {return bound-1;} };
        var a=new ArrayList<>(own); var b=new ArrayList<>(enemies);
        while(a.size()<12)a.add(monster(6,"Ember"));
        while(b.size()<12)b.add(enemies.getLast());
        return new ArenaMatch(1,"Arcane",a,"Rival",b,ArenaDifficulty.HARD,ArenaRules.legacyDefaults(),ordered);
    }
    private static void act(ArenaMatch m,ArenaMatch.Action action,int lane,int target,int index,ArenaMatch.Stance stance) {
        var v=m.view();m.act(v.matchId(),v.revision(),action,lane,target,index,stance);
    }
    private static int index(ArenaMatch m,Card c) {int i=m.view().hand().indexOf(c);assertTrue(i>=0,c.getName()+" not in hand");return i;}
    private static void deploy(ArenaMatch m,Card c,int slot,ArenaMatch.Stance stance){act(m,DEPLOY,slot,-1,index(m,c),stance);}
    private static void play(ArenaMatch m,Card c,int slot){act(m,TACTIC,slot,-1,index(m,c),STRIKE);}
    private static void end(ArenaMatch m){act(m,END_TURN,-1,-1,-1,STRIKE);}
    private static void cycle(ArenaMatch m,Card c){act(m,CYCLE,-1,-1,index(m,c),STRIKE);}
    private static boolean event(ArenaMatch m,String type,String name){return m.view().events().stream().anyMatch(e->e.type().equals(type)&&e.cardName().equals(name));}
    private static int enemyCount(ArenaMatch m){return (int)m.view().lanes().stream().filter(l->l.rival()!=null).count();}

    @Test void registryContainsTwelveOfEachAndUniqueArtwork() {
        assertEquals(24,ArenaTactic.values().length);
        assertEquals(12,Arrays.stream(ArenaTactic.values()).filter(t->t.getKind()==ArenaTactic.Kind.MAGIC).count());
        assertEquals(12,Arrays.stream(ArenaTactic.values()).filter(t->t.getKind()==ArenaTactic.Kind.TRAP).count());
        assertEquals(24,Arrays.stream(ArenaTactic.values()).map(ArenaTactic::getArtIndex).distinct().count());
        for(var t:ArenaTactic.values()) {
            assertTrue(t.getArtIndex()>=76&&t.getArtIndex()<=99);
            assertFalse(t.getShortDescription().isBlank());
            assertFalse(t.getDescription().isBlank());
        }
    }
    @Test void expansionArtworkContainsTwoCompleteEightCellAtlases() throws IOException {
        for (String kind : List.of("magic", "trap")) {
            var resource = new ClassPathResource("static/images/arcane-expansion-" + kind + ".png");
            try (var input = resource.getInputStream()) {
                var image = ImageIO.read(input);
                assertNotNull(image);
                assertEquals(1774, image.getWidth());
                assertEquals(887, image.getHeight());
                var signatures = new HashSet<Integer>();
                for (int cell = 0; cell < 8; cell++) {
                    int hash = 1;
                    for (int x = 1; x <= 4; x++) {
                        for (int y = 1; y <= 4; y++) {
                            hash = 31 * hash + image.getRGB((cell % 4 * 5 + x) * image.getWidth() / 20,
                                (cell / 4 * 5 + y) * image.getHeight() / 10);
                        }
                    }
                    signatures.add(hash);
                }
                assertEquals(8, signatures.size(), kind + " must contain eight distinct illustrations");
            }
        }
    }
    @Test void meditateRequiresPreparedSupportAndGuard() {
        Card a = monster(10, "Ember"), trap = support(ArenaTactic.ASHEN_AMBUSH);
        var m = game(List.of(a, trap, a, a), List.of(wall()));
        deploy(m, a, 0, GUARD);
        int baseline = m.view().lanes().get(0).player().defense();
        assertEquals(a.getDefense() + 250, baseline);
        play(m, trap, 0);
        assertEquals(baseline + a.getEffectStrength(), m.view().lanes().get(0).player().defense());
        act(m, UNDO, -1, -1, -1, STRIKE);
        assertEquals(baseline, m.view().lanes().get(0).player().defense());
    }
    @Test void vanguardRewardsMatchingStrikeAlly() {
        Card a = monster(9, "Ember"), b = monster(6, "Ember");
        var m = game(List.of(a, b, b, b), List.of(wall()));
        deploy(m, a, 0, STRIKE);
        int baseline = m.view().lanes().get(0).player().attack();
        assertEquals(a.getAttack() + 100, baseline);
        deploy(m, b, 1, STRIKE);
        assertEquals(baseline + a.getEffectStrength(), m.view().lanes().get(0).player().attack());
        act(m, UNDO, -1, -1, -1, STRIKE);
        assertEquals(baseline, m.view().lanes().get(0).player().attack());
        deploy(m, b, 1, GUARD);
        assertEquals(baseline, m.view().lanes().get(0).player().attack());
    }
    @Test void harmonyRewardsOppositeStanceNotJustMatchingElement() {
        Card a = monster(47, "Hollow"), b = monster(36, "Hollow");
        var m = game(List.of(a, b, b, b), List.of(wall()));
        deploy(m, b, 0, GUARD);
        end(m);
        deploy(m, a, 1, STRIKE);
        assertEquals(a.getAttack() + 100 + a.getEffectStrength(), m.view().lanes().get(1).player().attack());
        assertEquals(a.getDefense() - 100, m.view().lanes().get(1).player().defense());
        act(m, UNDO, -1, -1, -1, STRIKE);
        deploy(m, a, 1, GUARD);
        assertEquals(a.getDefense() + 250, m.view().lanes().get(1).player().defense());
    }
    @Test void momentumPiercesOnlyAgainstGuardAndIsConsumed() {
        var creature=monster(15,"Ember");var spell=support(ArenaTactic.FORGED_MOMENTUM);
        var m=game(List.of(creature,spell,creature,creature),List.of(wall()));
        deploy(m,creature,0,STRIKE);play(m,spell,0);end(m);
        var p=m.view().previews().stream().filter(x->x.opposingStat().equals("DEF")).findFirst().orElseThrow();
        assertTrue(p.modifiers().stream().anyMatch(x->x.contains("Forged Momentum")));
        assertTrue(p.damageToDefender()>0);
        act(m,ArenaMatch.Action.STRIKE,p.lane(),p.target(),-1,STRIKE);
        assertTrue(m.view().playerSupport().get(0).isEmpty());
    }
    @Test void cinderCovenantRequiresFormationAndBuffsBothMembers() {
        Card a=monster(7,"Ember"),b=monster(9,"Ember"),spell=support(ArenaTactic.CINDER_COVENANT);
        var m=game(List.of(a,b,spell,monster(6,"Ember")),List.of(wall()));
        assertThrows(IllegalArgumentException.class,()->play(m,spell,0));
        deploy(m,a,0,STRIKE);deploy(m,b,1,STRIKE);end(m);
        int x=m.view().lanes().get(0).player().attack(),y=m.view().lanes().get(1).player().attack();
        play(m,spell,0);assertEquals(x+350,m.view().lanes().get(0).player().attack());assertEquals(y+350,m.view().lanes().get(1).player().attack());
        assertFalse(m.view().canUndo());
    }
    @Test void compassSearchesOneMatchingMonster() {
        Card a=monster(22,"Tide"),spell=support(ArenaTactic.CURRENT_COMPASS),wanted=monster(23,"Tide");
        var m=game(List.of(a,spell,a,a,monster(7,"Ember"),wanted),List.of(wall()));
        deploy(m,a,0,GUARD);int deck=m.view().playerDeck();play(m,spell,0);
        assertEquals(deck-1,m.view().playerDeck());assertTrue(m.view().hand().contains(wanted));
        assertFalse(m.view().canUndo());
    }
    @Test void mistGateReturnsEnemyAndDoesNotDestroy() {
        Card a=monster(22,"Tide"),spell=support(ArenaTactic.MIST_GATE);
        var m=game(List.of(a,spell,a,a),List.of(wall()));
        deploy(m,a,0,GUARD);end(m);int n=enemyCount(m),hand=m.view().rivalHand(),discard=m.view().rivalDiscard();
        play(m,spell,0);
        assertEquals(n-1,enemyCount(m));assertEquals(hand+1,m.view().rivalHand());assertEquals(discard,m.view().rivalDiscard());
    }
    @Test void graveLanternRecoversSpentMonsterOncePerRound() {
        Card a=monster(38,"Hollow"),spell=support(ArenaTactic.GRAVE_LANTERN);
        var m=game(List.of(a,spell,spell,monster(41,"Hollow")),List.of(wall()));
        cycle(m,a);play(m,spell,0);assertTrue(m.view().hand().contains(a));
        assertEquals(1,m.view().playerDiscard());assertThrows(IllegalArgumentException.class,()->play(m,spell,0));
    }
    @Test void veilPactWeakensStrongestEnemy() {
        Card a=monster(38,"Hollow"),spell=support(ArenaTactic.VEIL_PACT);
        var m=game(List.of(a,spell,a,a),List.of(wall()));
        deploy(m,a,0,GUARD);end(m);
        int old=m.view().lanes().get(0).rival().defense();
        play(m,spell,0);assertEquals(old-350,m.view().lanes().get(0).rival().defense());
    }
    @Test void verdantBulwarkGivesVisibleGuardBonusAndCanBeUndone() {
        Card a=monster(52,"Ironwood"),spell=support(ArenaTactic.VERDANT_BULWARK);
        var m=game(List.of(a,spell,a,a),List.of(wall()));
        deploy(m,a,0,GUARD);int before=m.view().lanes().get(0).player().defense();
        play(m,spell,0);assertEquals(before+250,m.view().lanes().get(0).player().defense());
        act(m,UNDO,-1,-1,-1,STRIKE);
        assertEquals(before,m.view().lanes().get(0).player().defense());
    }
    @Test void thornRebirthRecoversIronwoodWithGuard() {
        Card a=monster(53,"Ironwood"),guard=monster(52,"Ironwood"),spell=support(ArenaTactic.THORN_REBIRTH);
        var m=game(List.of(a,guard,spell,guard),List.of(wall()));
        cycle(m,a);deploy(m,guard,0,GUARD);end(m);play(m,spell,0);
        assertTrue(m.view().hand().contains(a));assertFalse(m.view().canUndo());
    }
    @Test void furnaceEchoCancelsBackrowRemovalAndRevealsOnlyOnTrigger() {
        Card chant=support(ArenaTactic.WAR_CHANT),counter=support(ArenaTactic.FURNACE_ECHO);
        var enemy=monster(7,"Ember");
        var m=game(List.of(chant,counter,enemy,enemy),List.of(support(ArenaTactic.EMBER_PULSE),enemy,enemy,enemy));
        play(m,chant,0);play(m,counter,1);end(m);
        assertFalse(m.view().playerSupport().get(0).isEmpty());
        assertTrue(m.view().playerSupport().get(1).isEmpty());
        assertEquals(5750,m.view().rivalCore());
        assertTrue(event(m,"TRAP_TRIGGER",counter.getName()));
        assertFalse(event(m,"SUPPORT_BREAK",chant.getName()));
    }
    @Test void phantomTollTriggersOnHighLevelDeploymentAndWeakens() {
        Card a=monster(38,"Hollow"),trap=support(ArenaTactic.PHANTOM_TOLL),boss=monster(19,"Ember");
        var m=game(List.of(a,trap,a,a),List.of(boss));
        deploy(m,a,0,GUARD);play(m,trap,0);end(m);
        assertTrue(event(m,"TRAP_TRIGGER",trap.getName()));
        assertEquals(5650,m.view().rivalCore());
        assertTrue(m.view().rivalSupport().stream().allMatch(ArenaMatch.SupportView::isEmpty));
        assertTrue(m.view().lanes().stream().anyMatch(l->l.rival()!=null&&l.rival().modifiers().stream().anyMatch(x->x.contains("Weakened"))));
    }
    private static ArenaMatch battleTrap(ArenaTactic t,Card defender,Card attacker) {
        Card trap=support(t);
        var m=game(List.of(defender,trap,defender,defender),List.of(attacker));
        deploy(m,defender,0,GUARD);play(m,trap,0);end(m);end(m);
        assertTrue(event(m,"TRAP_TRIGGER",trap.getName()),t.name());
        assertTrue(m.view().playerSupport().get(0).isEmpty());
        return m;
    }
    @Test void ashenAmbushRetaliatesAgainstThreat() {
        var m=battleTrap(ArenaTactic.ASHEN_AMBUSH,monster(9,"Ember"),monster(19,"Ember"));
        assertEquals(5800,m.view().rivalCore());
    }
    @Test void riptideBindRespondsToHighLevelAttacker() {
        battleTrap(ArenaTactic.RIPTIDE_BIND,monster(22,"Tide"),monster(19,"Ember"));
    }
    @Test void undertowGateReturnsSurvivingLowLevelAttacker() {
        var enemy=Card.custom("Raider","Ember",Rarity.RARE,1500,150,"Test",6);
        var m=battleTrap(ArenaTactic.UNDERTOW_GATE,monster(23,"Tide"),enemy);
        assertTrue(event(m,"RECALL",enemy.getName()));
    }
    @Test void cryptReversalRespondsToThreatenedHollow() {
        battleTrap(ArenaTactic.CRYPT_REVERSAL,monster(38,"Hollow"),monster(19,"Ember"));
    }
    @Test void rootsnareAppliesNextClashWeakening() {
        var m=battleTrap(ArenaTactic.ROOTSNARE,monster(52,"Ironwood"),monster(19,"Ember"));
        assertTrue(m.view().lanes().stream().anyMatch(l->l.rival()!=null&&l.rival().modifiers().stream().anyMatch(x->x.contains("Weakened"))));
    }
    @Test void canopySanctuaryHealsAfterGuardClash() {
        var m=battleTrap(ArenaTactic.CANOPY_SANCTUARY,monster(52,"Ironwood"),monster(19,"Ember"));
        assertTrue(event(m,"HEAL","Canopy Sanctuary"));
    }
    @Test void relaySearchesMatchingSupportAndConsumesSharedLimit() {
        Card a=monster(36,"Hollow"),relay=monster(38,"Hollow"),wanted=support(ArenaTactic.GRAVE_LANTERN);
        var m=game(List.of(a,relay,a,a,monster(7,"Ember"),wanted),List.of(wall()));
        deploy(m,a,0,GUARD);deploy(m,relay,1,GUARD);
        assertTrue(m.view().hand().contains(wanted));assertFalse(m.view().canUndo());
    }
    @Test void anchorFormationResistsMistGate() {
        Card a=monster(22,"Tide"),spell=support(ArenaTactic.MIST_GATE),anchor=monster(26,"Tide");
        var m=game(List.of(a,spell,a,a),List.of(anchor));
        deploy(m,a,0,GUARD);end(m);
        assertTrue(enemyCount(m)>=2);
        assertThrows(IllegalArgumentException.class,()->play(m,spell,0));
    }
    @Test void breachBreaksAnOpposingSupportAfterSuccessfulAttack() {
        Card a=monster(45,"Hollow"),ally=monster(38,"Hollow"),trap=support(ArenaTactic.AEGIS_SEAL);
        var low=Card.custom("Low Guard","Ironwood",Rarity.COMMON,100,750,"Test",6);
        var m=game(List.of(a,ally,ally,ally),List.of(trap,low,low,low));
        deploy(m,a,0,STRIKE);deploy(m,ally,1,GUARD);end(m);
        var p=m.view().previews().stream().filter(x->x.lane()==0&&x.targetFalls()&&x.opposingStat().equals("DEF")).findFirst().orElseThrow();
        act(m,ArenaMatch.Action.STRIKE,0,p.target(),-1,STRIKE);
        assertTrue(event(m,"SUPPORT_BREAK",trap.getName()));
    }
}
