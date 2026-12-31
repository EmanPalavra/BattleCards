package ba.unze.battlecards;

import ba.unze.battlecards.model.Card;
import ba.unze.battlecards.model.CardDesign;
import ba.unze.battlecards.model.MonsterDesign;
import ba.unze.battlecards.model.Rarity;
import ba.unze.battlecards.model.UserAccount;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;
import org.thymeleaf.context.WebContext;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;
import org.thymeleaf.web.servlet.JakartaServletWebApplication;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class CatalogueTemplateTest {
    @Test
    void filteredPagePreservesParametersAndExposesIndividualRemovalLinks() {
        var card = Card.custom("Test Guardian", "Tide", Rarity.RARE, 900, 900, "Test", 35);
        var html = render(java.util.Collections.nCopies(24, card), 1, 70, "Guardian", "tide", "RARE", "MONSTER");

        assertTrue(html.contains("70 cards"));
        assertTrue(html.contains("Showing 25–48"));
        assertTrue(html.contains("data-catalogue-select"));
        assertTrue(html.contains("value=\"MONSTER\" data-tone=\"monster\" selected=\"selected\""));
        assertTrue(html.contains("aria-label=\"Remove card name filter: Guardian\""));
        assertTrue(html.contains("aria-label=\"Remove element filter\""));
        assertTrue(html.contains("q=Guardian&amp;element=tide&amp;rarity=RARE&amp;type=MONSTER&amp;p=2"));
        assertTrue(html.contains("aria-current=\"page\""));
        assertTrue(html.contains("data-catalogue-view"));
    }

    @Test
    void emptyResultsKeepFiltersAndProvideAReset() {
        var html = render(List.of(), 0, 0, "missing", "", "", "");
        assertTrue(html.contains("No matching cards"));
        assertTrue(html.contains("View all cards"));
        assertTrue(html.contains("Remove card name filter: missing"));
        assertFalse(html.contains("catalogue-pagination"));
        assertFalse(html.contains("data-catalogue-view"));
    }

    @Test
    void ironwoodCatalogueDisplaysEveryReconstructedMonster() {
        var cards = MonsterDesign.inventory().stream()
            .filter(design -> (design.artIndex() >= 51 && design.artIndex() <= 65)
                || design.artIndex() == 68 || design.artIndex() == 73)
            .map(design -> new Card(design.name(), "Ironwood", CardDesign.of(design.artIndex()).rarity(),
                design.attack(), design.defense(), "Monster description", design.artIndex()))
            .toList();
        assertEquals(17, cards.size());

        var html = render(cards, 0, cards.size(), "", "ironwood", "", "MONSTER");
        assertTrue(html.contains("17 cards"));
        for (var card : cards) {
            assertTrue(html.contains("artwork art-" + card.getArtIndex() + "\""), card.getName());
            assertTrue(html.contains("Inspect " + card.getName()), card.getName());
        }
    }

    private String render(List<Card> cards, int page, long total,
                          String query, String element, String rarity, String type) {
        var resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/");
        resolver.setSuffix(".html");
        resolver.setCharacterEncoding("UTF-8");
        var engine = new SpringTemplateEngine();
        engine.setTemplateResolver(resolver);
        var servlet = new MockServletContext();
        var request = new MockHttpServletRequest(servlet);
        var response = new MockHttpServletResponse();
        var exchange = JakartaServletWebApplication.buildApplication(servlet).buildExchange(request, response);
        var variables = new HashMap<String, Object>();
        variables.put("currentUser", new UserAccount("player", "hash", "USER"));
        variables.put("page", "cards");
        variables.put("cards", cards);
        variables.put("cardPage", new PageImpl<>(cards, PageRequest.of(page, 24), total));
        variables.put("owned", new HashMap<Long, Integer>());
        variables.put("q", query);
        variables.put("selectedElement", element);
        variables.put("selectedRarity", rarity);
        variables.put("selectedType", type);
        variables.put("elements", Map.of("tide", "Tide", "ember", "Ember", "ironwood", "Ironwood"));
        variables.put("rarities", Rarity.values());
        return engine.process("catalog", new WebContext(exchange, Locale.ENGLISH, variables));
    }
}
