package ba.unze.battlecards;

import ba.unze.battlecards.model.ArenaTactic;
import ba.unze.battlecards.model.Card;
import ba.unze.battlecards.model.CardDesign;
import ba.unze.battlecards.model.MonsterDesign;
import ba.unze.battlecards.model.Rarity;
import org.junit.jupiter.api.Test;
import org.springframework.web.util.HtmlUtils;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;
import org.thymeleaf.templateresolver.StringTemplateResolver;

import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

class CardFaceTemplateTest {
    private static final Pattern COPY = Pattern.compile(
        "<p\\b[^>]*class=\"card-description(?: card-effect)?\"[^>]*>(.*?)</p>", Pattern.DOTALL);

    private final SpringTemplateEngine engine = templateEngine();

    @Test
    void fullCardPrintsCompleteRulesForEveryMonsterAndSupportCard() {
        for (var design : java.util.stream.Stream.concat(MonsterDesign.inventory().stream(), MonsterDesign.majorExpansionInventory().stream()).toList()) {
            if (design.artIndex() < 6) continue;
            var card = new Card(design.name(), "Ember", CardDesign.of(design.artIndex()).rarity(),
                design.attack(), design.defense(), "Monster description", design.artIndex());
            assertEquals(card.isEffectMonster() ? card.getDetailedEffectText() : card.getDescription(),
                printedCopy(card), card.getName());
        }
        for (var tactic : ArenaTactic.values()) {
            var card = Card.support(tactic);
            assertEquals(card.getDetailedEffectText(), printedCopy(card), card.getName());
        }
    }

    @Test
    void normalMonsterRetainsItsDescription() {
        var card = Card.custom("Original Monster", "Tide", Rarity.COMMON, 800, 700,
            "A guardian with no effect.", 20);
        assertEquals(card.getDescription(), printedCopy(card));
    }

    private String printedCopy(Card card) {
        var context = new Context();
        context.setVariable("card", card);
        var html = engine.process("<article th:replace=\"~{cards :: face(${card},null,'full',true)}\"></article>", context);
        var match = COPY.matcher(html);
        assertTrue(match.find(), "Missing printed text for " + card.getName());
        return HtmlUtils.htmlUnescape(match.group(1));
    }

    private static SpringTemplateEngine templateEngine() {
        var engine = new SpringTemplateEngine();
        var templates = new ClassLoaderTemplateResolver();
        templates.setPrefix("templates/");
        templates.setSuffix(".html");
        templates.setCharacterEncoding("UTF-8");
        templates.setCheckExistence(true);
        templates.setOrder(1);
        var inline = new StringTemplateResolver();
        inline.setOrder(2);
        engine.addTemplateResolver(templates);
        engine.addTemplateResolver(inline);
        return engine;
    }
}
