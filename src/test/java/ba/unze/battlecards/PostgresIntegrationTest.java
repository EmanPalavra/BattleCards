package ba.unze.battlecards;
import ba.unze.battlecards.repository.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import java.util.UUID;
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
    @Test void fullUserAndAdminWorkflow() throws Exception {
        String username="test_"+UUID.randomUUID().toString().substring(0,8);
        mvc.perform(get("/")).andExpect(status().is3xxRedirection());
        mvc.perform(post("/register").with(csrf()).param("username",username).param("password","Testing123!"))
            .andExpect(redirectedUrl("/login?registered"));
        mvc.perform(post("/login").with(csrf()).param("username",username).param("password","Testing123!"))
            .andExpect(redirectedUrl("/"));
        mvc.perform(get("/").with(user(username))).andExpect(status().isOk());
        mvc.perform(get("/cards").with(user(username))).andExpect(status().isOk());
        mvc.perform(get("/packs").with(user(username))).andExpect(status().isOk());
        var pack=packs.findAll().getFirst();
        mvc.perform(post("/packs/{id}/open",pack.getId()).with(user(username)).with(csrf())).andExpect(redirectedUrl("/packs"));
        assertEquals(500-pack.getPrice(),users.findByUsername(username).orElseThrow().getCoins());
        assertEquals(pack.getCardCount(),collection.findCollection(username).stream().mapToInt(x->x.getQuantity()).sum());
        assertEquals(1,openings.findByAccountUsernameOrderByOpenedAtDesc(username).size());
        mvc.perform(get("/collection").with(user(username))).andExpect(status().isOk());
        mvc.perform(get("/history").with(user(username))).andExpect(status().isOk());
        mvc.perform(get("/admin").with(user(username))).andExpect(status().isForbidden());
        mvc.perform(get("/admin").with(user("admin").roles("ADMIN"))).andExpect(status().isOk());
        mvc.perform(get("/admin/cards/new").with(user("admin").roles("ADMIN"))).andExpect(status().isOk());
        String cardName="Integration "+UUID.randomUUID().toString().substring(0,8);
        mvc.perform(post("/admin/cards").with(user("admin").roles("ADMIN")).with(csrf())
            .param("name",cardName).param("element","Test").param("rarity","COMMON").param("attack","10").param("defense","20").param("description","Testing card").param("artIndex","0"))
            .andExpect(redirectedUrl("/admin"));
        var card=cards.findAll().stream().filter(c->c.getName().equals(cardName)).findFirst().orElseThrow();
        mvc.perform(put("/admin/cards/{id}",card.getId()).with(user("admin").roles("ADMIN")).with(csrf())
            .param("name",cardName).param("element","Test").param("rarity","RARE").param("attack","22").param("defense","20").param("description","Updated testing card").param("artIndex","1"))
            .andExpect(redirectedUrl("/admin"));
        assertEquals(22,cards.findById(card.getId()).orElseThrow().getAttack());
        mvc.perform(delete("/admin/cards/{id}",card.getId()).with(user("admin").roles("ADMIN")).with(csrf())).andExpect(redirectedUrl("/admin"));
        assertTrue(cards.findById(card.getId()).isEmpty());
    }
}
