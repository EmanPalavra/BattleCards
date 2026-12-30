package ba.unze.battlecards;

import ba.unze.battlecards.model.Card;
import ba.unze.battlecards.model.CardDesign;
import ba.unze.battlecards.model.MonsterDesign;
import ba.unze.battlecards.model.Rarity;
import ba.unze.battlecards.service.Skirmish;
import ba.unze.battlecards.service.Skirmish.Pick;
import ba.unze.battlecards.service.Skirmish.Stance;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static ba.unze.battlecards.service.Skirmish.Stance.BALANCED;
import static ba.unze.battlecards.service.Skirmish.Stance.GUARD;
import static ba.unze.battlecards.service.Skirmish.Stance.STRIKE;
import static org.junit.jupiter.api.Assertions.*;

class SkirmishTest {
    @Test void appliesStanceAndCurrentRoundEffectsToBothSides() {
        var overheat = isolated(20, STRIKE, BALANCED);
        assertEquals(3000, overheat.playerStats().attack());
        assertEquals(1250, overheat.playerStats().defense());
        assertEquals(2450, isolated(20, BALANCED, BALANCED).playerStats().attack());
        assertEquals(2450, isolated(18, GUARD, BALANCED).playerStats().defense());
        assertEquals(80, isolated(37, BALANCED, BALANCED).opponentStats().attack());
        assertEquals(1000, isolated(15, BALANCED, GUARD).opponentStats().defense());
        assertEquals(2800, isolated(35, GUARD, STRIKE).playerStats().defense());
        assertEquals(2100, isolated(35, BALANCED, STRIKE).playerStats().defense());
        assertEquals(1400, isolated(30, BALANCED, GUARD).playerStats().attack());
        assertEquals(1850, isolated(30, BALANCED, STRIKE).playerStats().defense());
        assertEquals(1100, isolated(9, BALANCED, STRIKE).playerStats().attack());
    }

    @Test void previousMonsterEffectsFollowOutcomeElementAndType() {
        Pick winner = inert(1001, "Ember", 1500, 1500, 10);
        Pick loser = inert(1002, "Ember", 100, 100, 10);
        Pick foe = inert(1003, "Tide", 650, 600, 21);
        assertEquals(1250, roundTwo(winner, designed(7, "Ember", BALANCED), foe).playerStats().attack());
        assertEquals(950, roundTwo(loser, designed(7, "Ember", BALANCED), foe).playerStats().attack());
        assertEquals(1870, roundTwo(inert(1004, "Ironwood", 800, 900, 51),
            designed(54, "Ironwood", BALANCED), foe).playerStats().defense());
        assertEquals(1450, roundTwo(winner, designed(66, "Ember", BALANCED), foe).playerStats().defense());
        assertEquals(1870, roundTwo(loser, designed(43, "Hollow", BALANCED), foe).playerStats().attack());

        Pick imp = designed(6, "Ember", BALANCED);
        Pick bruiser = inert(1005, "Tide", 1800, 1700, 25);
        Pick hound = designed(7, "Ember", BALANCED);
        assertEquals(1250, roundTwo(imp, hound, bruiser).playerStats().attack());
        assertEquals(950, roundTwo(imp, designed(7, "Tide", BALANCED), bruiser).playerStats().attack());
    }

    @Test void emberCountersDependOnTheOpposingStanceOrLevel() {
        assertEquals(1050, isolated(8, BALANCED, STRIKE).playerStats().defense());
        assertEquals(800, isolated(8, BALANCED, GUARD).playerStats().defense());
        assertEquals(2650, isolated(16, GUARD, STRIKE).playerStats().defense());
        assertEquals(2300, isolated(16, GUARD, BALANCED).playerStats().defense());
        assertEquals(2800, isolated(18, GUARD, STRIKE).playerStats().defense());
        assertEquals(2150, isolated(18, BALANCED, GUARD).playerStats().attack());
        assertEquals(850, isolated(74, BALANCED, GUARD).opponentStats().defense());
        assertEquals(1150, isolated(74, BALANCED, BALANCED).opponentStats().defense());

        Pick oracle = designed(17, "Ember", BALANCED);
        Pick squall = designed(32, "Tide", BALANCED);
        assertEquals(1400, firstRound(oracle, squall).opponentStats().attack());
        assertEquals(500, isolated(17, BALANCED, BALANCED).opponentStats().attack());
        assertEquals(new Skirmish.Stats(2000, 250), isolated(14, STRIKE, GUARD).playerStats());
    }

    @Test void emberFollowUpsRewardDistinctTeamSequences() {
        Pick winner = inert(1001, "Ember", 1500, 1500, 10);
        Pick loser = inert(1002, "Ember", 100, 100, 10);
        Pick foe = inert(1003, "Tide", 650, 600, 21);
        Pick wisp = designed(11, "Ember", BALANCED);
        Pick jackal = designed(12, "Ember", BALANCED);
        Pick seraph = designed(19, "Ember", BALANCED);
        Pick salamander = designed(13, "Ember", BALANCED);
        assertEquals(1550, roundTwo(loser, wisp, foe).playerStats().defense());
        assertEquals(1200, roundTwo(designed(9, "Tide", BALANCED), wisp, foe).playerStats().defense());
        assertEquals(1850, roundTwo(loser, jackal, foe).playerStats().attack());
        assertEquals(1500, roundTwo(winner, jackal, foe).playerStats().attack());
        assertEquals(2650, roundTwo(winner, seraph, foe).playerStats().attack());
        assertEquals(2250, roundTwo(loser, seraph, foe).playerStats().attack());
        assertEquals(2100, roundTwo(designed(62, "Ironwood", BALANCED), salamander, foe).playerStats().defense());
        assertEquals(1700, roundTwo(winner, salamander, foe).playerStats().defense());
        assertEquals(1100, roundTwo(designed(9, "Ember", BALANCED), designed(66, "Ember", BALANCED), foe)
            .playerStats().defense());
    }

    @Test void teamBudgetAndDistinctActiveSlotsControlDeployment() {
        Pick boss = designed(20, "Ember", STRIKE);
        Pick wall = designed(33, "Tide", GUARD);
        Pick support = designed(6, "Ember", BALANCED);
        var lowLevels = List.of(designed(9, "Ember", STRIKE), designed(52, "Ironwood", GUARD), designed(24, "Tide", GUARD));
        assertThrows(IllegalArgumentException.class, () -> Skirmish.play(List.of(boss, wall, support), lowLevels));
        assertThrows(IllegalArgumentException.class, () -> Skirmish.play(List.of(support, boss, support), lowLevels));
        var highLevels = List.of(designed(6, "Ember", GUARD), designed(19, "Ember", STRIKE), designed(27, "Tide", GUARD));
        assertEquals(3, Skirmish.play(lowLevels, highLevels).rounds().size());

        var commonDefense = List.of(designed(9, "Ember", BALANCED), designed(26, "Tide", BALANCED), designed(10, "Ember", GUARD));
        var rareBossTeam = List.of(designed(8, "Ember", STRIKE), designed(7, "Ember", STRIKE), designed(20, "Ember", STRIKE));
        var result = Skirmish.play(commonDefense, rareBossTeam);
        assertEquals(2, result.playerWins());
        assertEquals(1, result.opponentWins());
    }

    @Test void tideEffectsRewardFormationAndCounterTheOpposingStance() {
        Pick foam = designed(24, "Tide", BALANCED);
        Pick stag = designed(28, "Tide", BALANCED);
        Pick bruiser = inert(1005, "Ember", 1800, 1700, 25);
        assertEquals(2000, roundTwo(foam, stag, bruiser).playerStats().attack());
        assertEquals(1300, isolated(28, BALANCED, BALANCED).playerStats().attack());
        assertEquals(2050, roundTwo(designed(24, "Tide", GUARD), designed(27, "Tide", BALANCED), bruiser)
            .playerStats().defense());
        assertEquals(1650, roundTwo(designed(8, "Ember", GUARD), designed(27, "Tide", BALANCED), bruiser)
            .playerStats().defense());
        assertEquals(2100, isolated(71, BALANCED, BALANCED).playerStats().defense());
        assertEquals(2450, isolated(71, BALANCED, STRIKE).playerStats().defense());
        assertEquals(1800, isolated(32, BALANCED, GUARD).playerStats().attack());
        assertEquals(950, isolated(32, BALANCED, GUARD).opponentStats().defense());
        assertEquals(850, isolated(34, BALANCED, GUARD).opponentStats().defense());
        assertEquals(2700, isolated(75, BALANCED, STRIKE).playerStats().defense());
        assertEquals(2550, isolated(75, BALANCED, GUARD).playerStats().attack());
        assertEquals(new Skirmish.Stats(2100, 2250), isolated(75, BALANCED, BALANCED).playerStats());
        assertEquals("Gain 450 DEF vs Strike or 450 ATK vs Guard.",
            designed(75, "Tide", BALANCED).card().getQuickClashEffectText());
    }

    @Test void resolvesOffenseDefenseEffectsAndMixedTeamsDeterministically() {
        var teams = List.of(
            List.of(designed(6, "Ember", GUARD), designed(15, "Ember", STRIKE), designed(20, "Ember", STRIKE)),
            List.of(designed(54, "Ironwood", GUARD), designed(60, "Ironwood", GUARD), designed(65, "Ironwood", BALANCED)),
            List.of(designed(36, "Hollow", BALANCED), designed(44, "Hollow", STRIKE), designed(50, "Hollow", BALANCED)),
            List.of(designed(24, "Tide", GUARD), designed(30, "Tide", BALANCED), designed(34, "Tide", STRIKE)),
            List.of(designed(10, "Ember", GUARD), designed(25, "Tide", BALANCED), designed(74, "Ember", STRIKE))
        );
        for (var left : teams) {
            for (var right : teams) {
                var result = Skirmish.play(left, right);
                var reversed = Skirmish.play(right, left);
                assertEquals(result.playerWins(), reversed.opponentWins());
                assertEquals(result.opponentWins(), reversed.playerWins());
                assertEquals(3, result.rounds().size());
                assertTrue(result.rounds().stream().allMatch(round -> round.playerDamage() >= 0 && round.opponentDamage() >= 0));
            }
        }
    }

    @Test void emberLineupsCanBeatEachOtherElementWithoutAHighRarityBoss() {
        var harrier = designed(14, "Ember", STRIKE);
        var tortoise = designed(16, "Ember", GUARD);
        var opponents = List.of(
            List.of(designed(54, "Ironwood", GUARD), designed(60, "Ironwood", GUARD),
                designed(65, "Ironwood", BALANCED)),
            List.of(designed(36, "Hollow", BALANCED), designed(44, "Hollow", STRIKE),
                designed(50, "Hollow", BALANCED)),
            List.of(designed(24, "Tide", GUARD), designed(30, "Tide", BALANCED),
                designed(34, "Tide", STRIKE))
        );
        var ember = List.of(
            List.of(harrier, designed(74, "Ember", STRIKE), designed(12, "Ember", BALANCED)),
            List.of(designed(9, "Ember", STRIKE), designed(16, "Ember", STRIKE), designed(15, "Ember", STRIKE)),
            List.of(harrier, designed(15, "Ember", BALANCED), tortoise)
        );
        for (int index = 0; index < opponents.size(); index++) {
            assertEquals(2, Skirmish.play(ember.get(index), opponents.get(index)).playerWins());
        }
    }

    @Test void tideCanWinAgainstTheIronwoodRivalWithALevelTenTeam() {
        var tide = List.of(designed(29, "Tide", STRIKE), designed(25, "Tide", GUARD), designed(33, "Tide", GUARD));
        var ironwood = List.of(designed(54, "Ironwood", GUARD), designed(60, "Ironwood", GUARD),
            designed(65, "Ironwood", BALANCED));
        var result = Skirmish.play(tide, ironwood);
        assertEquals(List.of(1, 0, 0), result.rounds().stream().map(Skirmish.Round::getOutcome).toList());
        assertEquals("You win", result.getTitle());
    }

    private static Skirmish.Round isolated(int index, Stance self, Stance foe) {
        Pick target = new Pick(inert(1000, "Tide", 500, 1150, 21).card(), foe);
        return firstRound(designed(index, "Ember", self), target);
    }

    private static Skirmish.Round firstRound(Pick player, Pick opponent) {
        Pick low = inert(1001, "Ember", 10, 10, 7);
        Pick other = inert(1002, "Ember", 10, 10, 9);
        return Skirmish.play(List.of(player, low, other), List.of(opponent, low, other)).rounds().getFirst();
    }

    private static Skirmish.Round roundTwo(Pick previous, Pick next, Pick foe) {
        Pick low = inert(2000, "Ember", 10, 10, 7);
        Pick other = inert(2001, "Tide", 700, 850, 21);
        return Skirmish.play(List.of(previous, next, low), List.of(foe, other, low)).rounds().get(1);
    }

    private static Pick designed(int index, String element, Stance stance) {
        var design = MonsterDesign.legacyInventory().get(index);
        var card = new Card(design.name(), element, CardDesign.of(index).rarity(),
            design.attack(), design.defense(), "Test", index);
        ReflectionTestUtils.setField(card, "id", (long) index + 1);
        return new Pick(card, stance);
    }

    private static Pick inert(long id, String element, int attack, int defense, int art) {
        return new Pick(card(id, "Test " + id, element, attack, defense, art), BALANCED);
    }

    private static Card card(long id, String name, String element, int attack, int defense, int art) {
        var card = new Card(name, element, Rarity.COMMON, attack, defense, "Test", art);
        ReflectionTestUtils.setField(card, "id", id);
        return card;
    }
}
