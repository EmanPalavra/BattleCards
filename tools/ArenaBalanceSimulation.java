import ba.unze.battlecards.config.ArenaRules;
import ba.unze.battlecards.model.*;
import ba.unze.battlecards.service.ArenaMatch;
import ba.unze.battlecards.service.RivalDeckBuilder;
import java.util.*;

/**
 * Deterministic matchup smoke test. The scripted player uses only the public battle view;
 * the other side uses the production HARD AI. This is a diagnostic, not a competitive win-rate prediction.
 */
public class ArenaBalanceSimulation {
    record Sample(String name, List<Card> cards) {}
    record Result(int wins, int losses, int draws, int rounds, int actions) {
        Result add(ArenaMatch m, int actions) {
            return new Result(wins + (m.completion().outcome() == ArenaOutcome.VICTORY ? 1 : 0),
                losses + (m.completion().outcome() == ArenaOutcome.DEFEAT ? 1 : 0),
                draws + (m.completion().outcome() == ArenaOutcome.DRAW ? 1 : 0),
                rounds+m.completion().rounds(),this.actions+actions);
        }
    }
    static Card monster(int index, String element) {
        var d=MonsterDesign.inventory().get(index);
        return new Card(d.name(),element,CardDesign.of(index).rarity(),d.attack(),d.defense(),"Simulation",index);
    }
    static Sample sample(String name,int[] ids,ArenaTactic... tactics) {
        var cards=new ArrayList<Card>();
        for(int id:ids) {
            String element=(id>=6&&id<=20 || id==66 || id==70 || id==74)?"Ember":
                (id>=21&&id<=35 || id==67 || id==71 || id==75)?"Tide":
                (id>=36&&id<=50 || id==69 || id==72)?"Hollow":"Ironwood";
            cards.add(monster(id,element));
        }
        for(var tactic:tactics) cards.add(Card.support(tactic));
        return new Sample(name,List.copyOf(cards));
    }
    static List<Sample> samples() {
        return List.of(
            sample("Ember",new int[]{6,7,9,10,11,14,15,16,19,20,66,70},ArenaTactic.WAR_CHANT,ArenaTactic.WAR_CHANT,ArenaTactic.EMBER_PULSE,ArenaTactic.SNARE_RUNE),
            sample("Tide",new int[]{21,22,23,24,25,26,27,29,30,32,34,35},ArenaTactic.TIDAL_INSIGHT,ArenaTactic.TIDAL_INSIGHT,ArenaTactic.MENDING_SIGIL,ArenaTactic.SNARE_RUNE),
            sample("Hollow",new int[]{36,37,38,39,40,41,42,43,44,46,49,50},ArenaTactic.SNARE_RUNE,ArenaTactic.AEGIS_SEAL,ArenaTactic.MIRROR_WARD,ArenaTactic.WAR_CHANT),
            sample("Ironwood",new int[]{51,52,53,54,55,56,57,58,59,61,64,65},ArenaTactic.THORN_REBUKE,ArenaTactic.THORN_REBUKE,ArenaTactic.AEGIS_SEAL,ArenaTactic.WAR_CHANT),
            sample("Common/Rare mix",new int[]{7,9,9,10,11,14,15,15,29,29,70,70},ArenaTactic.WAR_CHANT,ArenaTactic.WAR_CHANT,ArenaTactic.AEGIS_SEAL,ArenaTactic.SNARE_RUNE)
        );
    }
    static void action(ArenaMatch m,ArenaMatch.Action a,int lane,int target,int hand,ArenaMatch.Stance stance) {
        var v=m.view(); m.act(v.matchId(),v.revision(),a,lane,target,hand,stance);
    }
    static boolean ally(ArenaMatch.View v,String element,ArenaMatch.Stance stance) {
        return v.lanes().stream().anyMatch(l->l.player()!=null && l.player().card().getElementFamilyLabel().equals(element)
            && (stance==null || l.player().stance()==stance));
    }
    static double attackScore(ArenaMatch.View v,ArenaMatch.AttackPreview p) {
        if (p.damageToDefender()>=v.rivalCore() && p.damageToAttacker()<v.playerCore()) return 100000;
        if (p.damageToAttacker()>=v.playerCore()) return -100000;
        return (p.targetFalls()?700:0)-(p.sourceFalls()?700:0)+p.damageToDefender()-p.damageToAttacker()*1.2;
    }
    record Play(int hand,ArenaMatch.Stance stance,double score){}
    static Play bestDeployment(ArenaMatch.View v) {
        Play best=null;
        int strongest=v.lanes().stream().filter(l->l.rival()!=null).mapToInt(l->l.rival().attack()).max().orElse(0);
        for(int i=0;i<v.hand().size();i++) {
            var c=v.hand().get(i); var summon=v.summons().get(i); if(!summon.playable())continue;
            boolean same=ally(v,c.getElementFamilyLabel(),null);
            for(var stance:ArenaMatch.Stance.values()) {
                double score=(stance==ArenaMatch.Stance.STRIKE? c.getAttack()*.85+c.getDefense()*.15:
                    c.getDefense()*.9+c.getAttack()*.1)-summon.tributes()*400+(summon.special()?350:0);
                if(stance==ArenaMatch.Stance.GUARD&&strongest>c.getAttack())score+=300;
                if(stance==ArenaMatch.Stance.STRIKE&&v.isRivalFieldEmpty())score+=160;
                var e=c.getEffect(); int power=c.getEffectStrength();
                if(same && (e==MonsterDesign.Effect.REFUND||e==MonsterDesign.Effect.CHANNEL||e==MonsterDesign.Effect.SEARCH||e==MonsterDesign.Effect.RELAY||e==MonsterDesign.Effect.FAMILIAR||e==MonsterDesign.Effect.LOCKDOWN||e==MonsterDesign.Effect.PURGE))score+=350;
                if(same && e==MonsterDesign.Effect.RECALL && v.playerCore()>400 && v.rivalHand()<6 && v.lanes().stream().anyMatch(l->l.rival()!=null&&l.rival().card().getRank()<=power))score+=650;
                if(same && (e==MonsterDesign.Effect.ROOT||e==MonsterDesign.Effect.BASTION) && stance==ArenaMatch.Stance.GUARD)score+=power*.7;
                if(same && e==MonsterDesign.Effect.BOND && stance==ArenaMatch.Stance.STRIKE)score+=power*.7;
                if(e==MonsterDesign.Effect.OVERHEAT&&stance==ArenaMatch.Stance.STRIKE)score+=power*.5;
                if(e==MonsterDesign.Effect.HUNTER && v.lanes().stream().anyMatch(l->l.rival()!=null&&l.rival().card().getRank()>=c.getRank()+2))score+=300;
                if(e==MonsterDesign.Effect.RECLAIM||e==MonsterDesign.Effect.SALVAGE||e==MonsterDesign.Effect.BACKLASH||e==MonsterDesign.Effect.RECRUIT)score+=150;
                if(best==null||score>best.score())best=new Play(i,stance,score);
            }
        }
        return best;
    }
    static boolean supportUseful(ArenaMatch.View v,ArenaTactic t) {
        return switch(t) {
            case TIDAL_INSIGHT -> ally(v,"Tide",null) && v.playerDeck()>0;
            case MENDING_SIGIL -> v.playerCore()<=v.coreMax()-500;
            case EMBER_PULSE -> ally(v,"Ember",ArenaMatch.Stance.STRIKE)||v.rivalCore()<=300;
            case WAR_CHANT -> v.round()>1&&v.lanes().stream().anyMatch(l->l.player()!=null&&l.player().ready()&&l.player().stance()==ArenaMatch.Stance.STRIKE);
            case THORN_REBUKE -> v.lanes().stream().anyMatch(l->l.player()!=null&&l.player().stance()==ArenaMatch.Stance.GUARD)&&!v.isRivalFieldEmpty();
            case SNARE_RUNE -> !v.isRivalFieldEmpty()&&v.lanes().stream().anyMatch(l->l.player()!=null);
            case AEGIS_SEAL,MIRROR_WARD -> !v.isRivalFieldEmpty()&&v.lanes().stream().filter(l->l.player()!=null).count()<=1;
            case FORGED_MOMENTUM -> ally(v,"Ember",ArenaMatch.Stance.STRIKE) && v.lanes().stream().anyMatch(l->l.rival()!=null&&l.rival().stance()==ArenaMatch.Stance.GUARD);
            case CINDER_COVENANT,CURRENT_COMPASS,MIST_GATE,GRAVE_LANTERN,VEIL_PACT,THORN_REBIRTH -> true;
            case VERDANT_BULWARK,ROOTSNARE,CANOPY_SANCTUARY -> ally(v,"Ironwood",ArenaMatch.Stance.GUARD);
            case ASHEN_AMBUSH -> ally(v,"Ember",null) && !v.isRivalFieldEmpty();
            case FURNACE_ECHO -> v.playerSupport().stream().anyMatch(x->!x.isEmpty());
            case RIPTIDE_BIND -> ally(v,"Tide",null) && v.lanes().stream().anyMatch(l->l.rival()!=null&&l.rival().card().getRank()>=4);
            case UNDERTOW_GATE -> ally(v,"Tide",ArenaMatch.Stance.GUARD) && !v.isRivalFieldEmpty();
            case PHANTOM_TOLL,CRYPT_REVERSAL -> ally(v,"Hollow",null);
        };
    }
    static int countCards(ArenaMatch.View v, boolean player) {
        return (player ? v.playerDeck()+v.hand().size()+v.playerDiscard() : v.rivalDeck()+v.rivalHand()+v.rivalDiscard())
            + (int)v.lanes().stream().filter(l->(player?l.player():l.rival())!=null).count()
            + (int)(player?v.playerSupport():v.rivalSupport()).stream().filter(x->!x.isEmpty()).count();
    }
    static int simulate(ArenaMatch m) {
        int actions=0;
        int ownCount=countCards(m.view(),true), rivalCount=countCards(m.view(),false);
        while(m.view().isActive()&&actions++<500) {
            var v=m.view();
            if(countCards(v,true)!=ownCount||countCards(v,false)!=rivalCount) throw new IllegalStateException("Card conservation failed");
            if(v.isDeployPhase()) {
                if(v.canRedraw() && !v.canDeploy()) { action(m,ArenaMatch.Action.REDRAW,-1,-1,-1,ArenaMatch.Stance.STRIKE);continue; }
                var choice=bestDeployment(v);
                if(choice!=null) {
                    var summon=v.summons().get(choice.hand());
                    int destination=summon.zones().stream()
                        .min(Comparator.comparingInt(i->v.lanes().get(i).player()==null?0:Math.max(v.lanes().get(i).player().attack(),v.lanes().get(i).player().defense())))
                        .orElseThrow();
                    action(m,ArenaMatch.Action.DEPLOY,destination,-1,choice.hand(),choice.stance());continue;
                }
                var support=v.playerSupport().stream().filter(ArenaMatch.SupportView::isEmpty).findFirst().orElse(null);
                var tactic=v.tactics().stream().filter(t->t.playable()&&supportUseful(v,t.card().getTactic())).findFirst().orElse(null);
                if(support!=null&&tactic!=null) {
                    int target=!tactic.choices().isEmpty()?tactic.choices().getFirst().value():tactic.targets().isEmpty()?-1:tactic.targets().getFirst();
                    action(m,ArenaMatch.Action.TACTIC,support.index(),target,tactic.index(),ArenaMatch.Stance.STRIKE);continue;
                }
                var ability=v.abilities().stream().filter(ArenaMatch.AbilityView::isPlayable)
                    .filter(a->v.playerCore()>a.cost()+400)
                    .filter(a->v.lanes().get(a.lane()).player().stance()==ArenaMatch.Stance.GUARD
                        || !v.isRivalFieldEmpty() && v.previews().stream().filter(p->p.lane()==a.lane()).noneMatch(p->attackScore(v,p)>0))
                    .findFirst().orElse(null);
                if(ability!=null) {
                    action(m,ArenaMatch.Action.ACTIVATE,ability.lane(),ability.targets().getFirst().value(),-1,ArenaMatch.Stance.STRIKE);continue;
                }
                if(v.normalAvailable() && v.canCycle() && v.playerCore()>1500 && v.hand().size()>=4 && !v.canDeploy()) {
                    int index=0;
                    for(int i=1;i<v.hand().size();i++) if(v.hand().get(i).getTributeCount()>v.hand().get(index).getTributeCount()) index=i;
                    action(m,ArenaMatch.Action.CYCLE,-1,-1,index,ArenaMatch.Stance.STRIKE);continue;
                }
                boolean switched=false;
                for(var l:v.lanes()) {
                    var u=l.player(); if(u==null||!u.ready()||u.switched()||v.round()==1)continue;
                    if(u.stance()==ArenaMatch.Stance.GUARD) {
                        int atk=u.card().getAttack();
                        if(v.isRivalFieldEmpty()||v.lanes().stream().filter(x->x.rival()!=null).anyMatch(x->atk>(x.rival().stance()==ArenaMatch.Stance.GUARD?x.rival().defense():x.rival().attack()))) {
                            action(m,ArenaMatch.Action.SWITCH,l.index(),-1,-1,ArenaMatch.Stance.STRIKE);switched=true;break;
                        }
                    } else if(v.previews().stream().filter(p->p.lane()==l.index()).noneMatch(p->attackScore(v,p)>0)
                            && u.card().getDefense()>u.attack()) {
                        action(m,ArenaMatch.Action.SWITCH,l.index(),-1,-1,ArenaMatch.Stance.GUARD);switched=true;break;
                    }
                }
                if(switched)continue;
            }
            var attack=v.previews().stream().filter(p->attackScore(v,p)>0).max(Comparator.comparingDouble(p->attackScore(v,p))).orElse(null);
            if(attack!=null) action(m,ArenaMatch.Action.STRIKE,attack.lane(),attack.target(),-1,ArenaMatch.Stance.STRIKE);
            else action(m,ArenaMatch.Action.END_TURN,-1,-1,-1,ArenaMatch.Stance.STRIKE);
            var after=m.view();
            if(after.hand().size()>6 || after.playerCore()<0 || after.rivalCore()<0)throw new IllegalStateException("Invalid combat state");
        }
        if(m.view().isActive())throw new IllegalStateException("Simulation did not terminate");
        if(countCards(m.view(),true)!=ownCount||countCards(m.view(),false)!=rivalCount) throw new IllegalStateException("Final card conservation failed");
        return actions;
    }
    static List<Sample> fullSamples(int size) {
        var catalogue=new ArrayList<Card>();
        for(int i=6;i<76;i++) {
            String element=(i<=20||i==66||i==70||i==74)?"Ember":
                (i<=35||i==67||i==71||i==75)?"Tide":
                (i<=50||i==69||i==72)?"Hollow":"Ironwood";
            catalogue.add(monster(i,element));
        }
        for(var tactic:ArenaTactic.values()) catalogue.add(Card.support(tactic));
        return List.of("ember","tide","hollow","ironwood").stream()
            .map(element->new Sample(element+" "+size,RivalDeckBuilder.build(catalogue,element,size,new Random(7)))).toList();
    }

    public static void main(String[] args) {
        int trials=args.length==0?24:Integer.parseInt(args[0]);
        var samples=args.length>1?fullSamples(Integer.parseInt(args[1])):samples();
        System.out.println("Each cell: W/L/D, average rounds; scripted player vs production HARD AI.");
        var total=new Result(0,0,0,0,0);
        for(var a:samples){
            var row=new Result(0,0,0,0,0);
            for(var b:samples){
                var tally=new Result(0,0,0,0,0);
                for(int seed=0;seed<trials;seed++){
                    var m=new ArenaMatch(1,a.name(),a.cards(),b.name(),b.cards(),ArenaDifficulty.HARD,ArenaRules.defaults(),new Random(137L+seed*101L));
                    int n=simulate(m);
                    tally=tally.add(m,n); row=row.add(m,n); total=total.add(m,n);
                }
                System.out.printf(Locale.ROOT,"%s vs %s: %d/%d/%d, %.1f rounds%n",a.name(),b.name(),tally.wins(),tally.losses(),tally.draws(),(double)tally.rounds()/trials);
            }
            System.out.printf(Locale.ROOT,"%s aggregate: %d/%d/%d (%.1f%% wins)%n",a.name(),row.wins(),row.losses(),row.draws(),100.0*row.wins()/(trials*samples.size()));
        }
        int games=total.wins()+total.losses()+total.draws();
        System.out.printf(Locale.ROOT,"%d completed games, %.2f mean rounds, %.2f mean actions%n",games,(double)total.rounds()/games,(double)total.actions()/games);
    }
}
