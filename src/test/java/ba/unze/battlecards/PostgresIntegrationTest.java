package ba.unze.battlecards;
import ba.unze.battlecards.repository.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.UUID;
import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
@SpringBootTest
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named="BATTLECARDS_RUN_IT",matches="true")
class PostgresIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired UserAccountRepository users;
    @Autowired PackRepository packs;
    @Autowired CardRepository cards;
    @Autowired UserCardRepository collection;
    @Autowired PackOpeningRepository openings;

    @Test void rememberedSessionCanSaveAndRemoveAnAvatar() throws Exception {
        String username = "profile_" + UUID.randomUUID().toString().substring(0, 8);
        mvc.perform(post("/register").with(csrf()).param("username", username).param("password", "Testing123!"))
            .andExpect(redirectedUrl("/login?registered"));

        var rememberCookie = mvc.perform(post("/login").with(csrf()).param("username", username)
                .param("password", "Testing123!").param("remember-me", "true"))
            .andExpect(redirectedUrl("/"))
            .andExpect(cookie().httpOnly("remember-me", true))
            .andReturn().getResponse().getCookie("remember-me");
        assertNotNull(rememberCookie);
        assertEquals(30 * 24 * 60 * 60, rememberCookie.getMaxAge());

        // This request has only the persistent cookie, as after reopening the browser.
        var remembered = mvc.perform(get("/profile").cookie(rememberCookie))
            .andExpect(status().isOk())
            .andExpect(content().string(containsString(username)))
            .andReturn();
        var session = (MockHttpSession) remembered.getRequest().getSession(false);
        var renewedCookie = remembered.getResponse().getCookie("remember-me");
        assertNotNull(session);
        assertNotNull(renewedCookie);

        var source = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(320, 240, BufferedImage.TYPE_INT_RGB), "PNG", source);
        mvc.perform(post("/profile/avatar").session(session).contentType("image/png").content(source.toByteArray()))
            .andExpect(status().isForbidden());
        mvc.perform(post("/profile/avatar").session(session).with(csrf().asHeader())
                .contentType("image/png").content("invalid image"))
            .andExpect(status().isBadRequest());
        mvc.perform(post("/profile/avatar").session(session).with(csrf().asHeader())
                .contentType("image/png").content(source.toByteArray()))
            .andExpect(status().isNoContent());

        var saved = mvc.perform(get("/profile/avatar").session(session))
            .andExpect(status().isOk())
            .andExpect(content().contentType("image/jpeg"))
            .andExpect(header().string("Cache-Control", containsString("no-store")))
            .andReturn().getResponse().getContentAsByteArray();
        BufferedImage avatar = ImageIO.read(new ByteArrayInputStream(saved));
        assertEquals(192, avatar.getWidth());
        assertEquals(192, avatar.getHeight());
        mvc.perform(get("/profile/avatar").with(user("admin").roles("ADMIN"))).andExpect(status().isNotFound());

        mvc.perform(post("/profile/avatar/remove").session(session).with(csrf())).andExpect(redirectedUrl("/profile"));
        mvc.perform(get("/profile/avatar").session(session)).andExpect(status().isNotFound());
        mvc.perform(post("/logout").session(session).cookie(renewedCookie).with(csrf()))
            .andExpect(redirectedUrl("/login?logout"))
            .andExpect(cookie().maxAge("remember-me", 0));
        mvc.perform(get("/profile").cookie(renewedCookie)).andExpect(status().is3xxRedirection());
    }

    @Test void fullUserAndAdminWorkflow() throws Exception {
        String username="test_"+UUID.randomUUID().toString().substring(0,8);
        mvc.perform(get("/")).andExpect(status().is3xxRedirection());
        mvc.perform(post("/register").with(csrf()).param("username",username).param("password","Testing123!"))
            .andExpect(redirectedUrl("/login?registered"));
        mvc.perform(post("/login").with(csrf()).param("username",username).param("password","Testing123!"))
            .andExpect(redirectedUrl("/"));
        mvc.perform(get("/").with(user(username))).andExpect(status().isOk());
        mvc.perform(get("/cards").with(user(username))).andExpect(status().isOk())
            .andExpect(content().string(containsString("Starfall Nautilus")));
        mvc.perform(get("/packs").with(user(username))).andExpect(status().isOk());
        assertEquals(500, users.findByUsername(username).orElseThrow().getCoins());
        mvc.perform(post("/packs/daily-coins").with(user(username)).with(csrf())).andExpect(redirectedUrl("/packs"));
        mvc.perform(post("/packs/daily-coins").with(user(username)).with(csrf())).andExpect(redirectedUrl("/packs"));
        assertEquals(1000, users.findByUsername(username).orElseThrow().getCoins());
        var pack=packs.findAll().getFirst();
        mvc.perform(post("/packs/{id}/open",pack.getId()).with(user(username)).with(csrf())).andExpect(redirectedUrl("/packs"));
        assertEquals(1000-pack.getPrice(),users.findByUsername(username).orElseThrow().getCoins());
        assertEquals(pack.getCardCount(),collection.findCollection(username).stream().mapToInt(x->x.getQuantity()).sum());
        assertEquals(1,openings.findByAccountUsernameOrderByOpenedAtDesc(username).size());
        mvc.perform(get("/collection").with(user(username))).andExpect(status().isOk());
        mvc.perform(get("/history").with(user(username))).andExpect(status().isOk());
        mvc.perform(get("/admin").with(user(username))).andExpect(status().isForbidden());
        mvc.perform(get("/admin").with(user("admin").roles("ADMIN"))).andExpect(status().isOk());
        mvc.perform(get("/admin/cards/new").with(user("admin").roles("ADMIN"))).andExpect(status().isOk());
        String cardName="Integration "+UUID.randomUUID().toString().substring(0,8);
        mvc.perform(post("/admin/cards").with(user("admin").roles("ADMIN")).with(csrf())
            .param("name",cardName).param("element","Test").param("rarity","COMMON").param("attack","10").param("defense","20").param("description","Testing card").param("artIndex","75"))
            .andExpect(redirectedUrl("/admin"));
        var card=cards.findAll().stream().filter(c->c.getName().equals(cardName)).findFirst().orElseThrow();
        assertEquals(75, card.getArtIndex());
        mvc.perform(put("/admin/cards/{id}",card.getId()).with(user("admin").roles("ADMIN")).with(csrf())
            .param("name",cardName).param("element","Test").param("rarity","RARE").param("attack","22").param("defense","20").param("description","Updated testing card").param("artIndex","1"))
            .andExpect(redirectedUrl("/admin"));
        assertEquals(22,cards.findById(card.getId()).orElseThrow().getAttack());
        mvc.perform(delete("/admin/cards/{id}",card.getId()).with(user("admin").roles("ADMIN")).with(csrf())).andExpect(redirectedUrl("/admin"));
        assertTrue(cards.findById(card.getId()).isEmpty());
    }
}
