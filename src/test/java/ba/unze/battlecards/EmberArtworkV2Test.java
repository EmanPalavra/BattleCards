package ba.unze.battlecards;

import ba.unze.battlecards.model.Card;
import ba.unze.battlecards.model.CardDesign;
import ba.unze.battlecards.model.MonsterDesign;
import ba.unze.battlecards.service.ArenaMatch;
import ba.unze.battlecards.service.CollectionService;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;
import org.thymeleaf.templateresolver.StringTemplateResolver;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class EmberArtworkV2Test {
    private static final List<Integer> ART_INDICES = IntStream.concat(
        IntStream.rangeClosed(6, 20), IntStream.of(66, 70, 74)).boxed().toList();

    @Test
    void allReconstructedArtworkIsPackagedAndMappedToItsOriginalIdentity() throws IOException {
        var css = new ClassPathResource("static/css/collector-assets.css")
            .getContentAsString(StandardCharsets.UTF_8);
        for (int index : ART_INDICES) {
            var filename = String.format(java.util.Locale.ROOT, "bc-%02d.webp", index);
            var path = "static/images/cards/" + filename;
            var asset = new ClassPathResource(path);
            assertTrue(asset.exists(), path);
            byte[] bytes = asset.getContentAsByteArray();
            assertTrue(bytes.length > 12, path);
            assertEquals("RIFF", new String(bytes, 0, 4, StandardCharsets.US_ASCII), path);
            assertEquals("WEBP", new String(bytes, 8, 4, StandardCharsets.US_ASCII), path);
            assertTrue(css.contains(".artwork.art-" + index + " { background: url('../images/cards/"
                + filename + "') center / cover; }"), path);
        }
    }

    @Test
    void fullMiniArenaAndBoosterCardFragmentsRenderTheSameArtworkForEveryMonster() {
        var engine = engine();
        for (int index : ART_INDICES) {
            var design = MonsterDesign.inventory().stream()
                .filter(monster -> monster.artIndex() == index).findFirst().orElseThrow();
            var card = new Card(design.name(), "Ember", CardDesign.of(index).rarity(),
                design.attack(), design.defense(), "Ember monster", index);
            var context = new Context();
            context.setVariable("card", card);
            context.setVariable("unit", new ArenaMatch.UnitView(card, ArenaMatch.Stance.GUARD,
                true, false, card.getAttack(), card.getDefense(), List.of()));
            context.setVariable("pull", new CollectionService.Pull(card, true, 1));

            for (String fragment : List.of(
                "<article th:replace=\"~{fragments :: card(${card},null)}\"></article>",
                "<article th:replace=\"~{cards :: face(${card},1,'mini',true)}\"></article>",
                "<article th:replace=\"~{cards :: face(${card},1,'mini',false)}\"></article>",
                "<div th:replace=\"~{arena-unit :: unit(${unit})}\"></div>",
                "<div th:replace=\"~{pack-opening :: result(${pull})}\"></div>")) {
                var html = engine.process(fragment, context);
                assertTrue(html.contains("artwork art-" + index + "\""), card.getName() + ": " + fragment);
                assertTrue(html.contains(card.getName() + " illustration"), card.getName());
            }
        }
    }

    private static SpringTemplateEngine engine() {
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

