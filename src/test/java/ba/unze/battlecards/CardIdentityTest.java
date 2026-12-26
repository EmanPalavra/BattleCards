package ba.unze.battlecards;

import ba.unze.battlecards.model.Card;
import ba.unze.battlecards.model.CardDesign;
import ba.unze.battlecards.model.MonsterDesign;
import ba.unze.battlecards.model.PackCover;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CardIdentityTest {
    @Test
    void originalIdentitySurvivesNameAndIllustrationChanges() {
        var design = MonsterDesign.inventory().get(20);
        var card = new Card(design.name(), "Ember", CardDesign.of(20).rarity(), design.attack(),
            design.defense(), "Original description", 20);
        int weight = PackCover.EMBER.weight(card);
        card.update("Different name", "Ember", card.getRarity(), card.getAttack(), card.getDefense(),
            "Edited description", 19);
        assertEquals(20, card.getDesignIndex());
        assertEquals(design.effect(), card.getEffect());
        assertEquals(design.level(), card.getRank());
        assertEquals(weight, PackCover.EMBER.weight(card));
    }

    @Test
    void customCardCannotInheritAnOriginalDesignByUsingItsNameAndIllustration() {
        var design = MonsterDesign.inventory().get(20);
        var card = Card.custom(design.name(), "Ember", CardDesign.of(20).rarity(), 100, 100, "Custom", 20);
        assertNull(card.getDesignIndex());
        assertEquals(MonsterDesign.Effect.NONE, card.getEffect());
        assertEquals(4, PackCover.EMBER.weight(card));
    }
}
