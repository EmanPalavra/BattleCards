package ba.unze.battlecards;

import ba.unze.battlecards.model.Card;
import ba.unze.battlecards.model.Rarity;
import ba.unze.battlecards.service.ArenaMatch;
import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Random;
import static org.junit.jupiter.api.Assertions.*;

class ArenaMatchTest {
    private ArenaMatch match() {
        Card card = Card.custom("Test sentinel", "Ember", Rarity.COMMON, 1000, 900, "A test creature.", 6);
        Card foe = Card.custom("Test rival", "Tide", Rarity.COMMON, 800, 900, "Rival creature.", 21);
        return new ArenaMatch("Test deck", List.of(card, card, card, card, card, card, card, card),
            "Rival", List.of(foe, foe, foe, foe, foe, foe, foe, foe), new Random(10));
    }

    private void act(ArenaMatch match, ArenaMatch.Action action, int lane, int card, ArenaMatch.Stance stance) {
        var view = match.view();
        match.act(view.matchId(), view.revision(), action, lane, card, stance);
    }

    @Test void deploymentUsesEnergyAndWaitsUntilNextTurn() {
        var match = match();
        var before = match.view();
        act(match, ArenaMatch.Action.DEPLOY, 0, 0, ArenaMatch.Stance.STRIKE);
        var after = match.view();
        assertEquals(3 - before.hand().getFirst().getRank(), after.energy());
        assertFalse(after.lanes().getFirst().player().ready());
        assertFalse(after.canDeploy());
        assertThrows(IllegalArgumentException.class, () -> act(match, ArenaMatch.Action.STRIKE, 0, -1, ArenaMatch.Stance.STRIKE));
        assertThrows(IllegalArgumentException.class, () -> act(match, ArenaMatch.Action.DEPLOY, 1, 0, ArenaMatch.Stance.STRIKE));
        act(match, ArenaMatch.Action.END_TURN, -1, -1, ArenaMatch.Stance.STRIKE);
        assertEquals(2, match.view().round());
        assertTrue(match.view().lanes().getFirst().player().ready());
        act(match, ArenaMatch.Action.STRIKE, 0, -1, ArenaMatch.Stance.STRIKE);
        assertFalse(match.view().lanes().getFirst().player().ready());
        assertFalse(match.view().deployPhase());
        assertThrows(IllegalArgumentException.class, () -> act(match, ArenaMatch.Action.STRIKE, 0, -1, ArenaMatch.Stance.STRIKE));
    }

    @Test void staleRevisionInvalidLanesAndConcessionAreSafe() {
        var match = match();
        var before = match.view();
        assertThrows(IllegalArgumentException.class, () -> act(match, ArenaMatch.Action.DEPLOY, 8, 0, ArenaMatch.Stance.GUARD));
        assertEquals(0, match.view().revision());
        act(match, ArenaMatch.Action.DEPLOY, 0, 0, ArenaMatch.Stance.GUARD);
        assertThrows(IllegalArgumentException.class, () -> match.act(before.matchId(), before.revision(), ArenaMatch.Action.END_TURN, -1, -1, ArenaMatch.Stance.STRIKE));
        act(match, ArenaMatch.Action.CONCEDE, -1, -1, ArenaMatch.Stance.STRIKE);
        assertEquals(ArenaMatch.Outcome.DEFEAT, match.view().outcome());
        assertThrows(IllegalArgumentException.class, () -> act(match, ArenaMatch.Action.END_TURN, -1, -1, ArenaMatch.Stance.STRIKE));
    }

    @Test void laneControlCanDestroyTheRivalCore() {
        Card strong = Card.custom("Vanguard", "Ember", Rarity.COMMON, 1600, 700, "Test unit", 6);
        Card weak = Card.custom("Scout", "Tide", Rarity.COMMON, 50, 50, "Test unit", 21);
        var match = new ArenaMatch("Deck", java.util.Collections.nCopies(12, strong), "Rival",
            java.util.Collections.nCopies(12, weak), new Random(4));
        for (int turn = 0; turn < ArenaMatch.MAX_ROUNDS && match.view().isActive(); turn++) {
            var state = match.view();
            if (state.canDeploy()) {
                int lane = state.lanes().stream().filter(item -> item.player() == null).findFirst().orElseThrow().index();
                act(match, ArenaMatch.Action.DEPLOY, lane, 0, ArenaMatch.Stance.STRIKE);
            }
            for (var lane : match.view().lanes()) {
                if (match.view().isActive() && lane.player() != null && lane.player().ready()) {
                    act(match, ArenaMatch.Action.STRIKE, lane.index(), -1, ArenaMatch.Stance.STRIKE);
                }
            }
            if (match.view().isActive()) act(match, ArenaMatch.Action.END_TURN, -1, -1, ArenaMatch.Stance.STRIKE);
        }
        assertEquals(ArenaMatch.Outcome.VICTORY, match.view().outcome());
        assertEquals(0, match.view().rivalCore());
        assertTrue(match.view().playerCore() > 0);
    }
}
