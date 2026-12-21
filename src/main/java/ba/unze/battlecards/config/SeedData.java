package ba.unze.battlecards.config;

import ba.unze.battlecards.model.Card;
import ba.unze.battlecards.model.Pack;
import ba.unze.battlecards.model.PackCover;
import ba.unze.battlecards.model.Rarity;
import ba.unze.battlecards.model.UserAccount;
import ba.unze.battlecards.repository.CardRepository;
import ba.unze.battlecards.repository.PackRepository;
import ba.unze.battlecards.repository.UserAccountRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.IntStream;

@Configuration
public class SeedData {
    private static final List<String> LEGACY_CARDS = List.of(
        "Inferno Dragon", "Phantom Knight", "Frost Titan", "Forest Guardian", "Bone Warrior", "Celestial Phoenix"
    );

    @Bean
    CommandLineRunner seed(UserAccountRepository users, CardRepository cards, PackRepository packs,
                           PasswordEncoder encoder, JdbcTemplate jdbc, TransactionTemplate transaction,
                           @Value("${battlecards.demo.enabled}") boolean enabled,
                           @Value("${battlecards.admin.password}") String password) {
        return args -> {
            if (!enabled) return;

            var rows = new ClassPathResource("starter-cards.txt").getContentAsString(StandardCharsets.UTF_8)
                .lines().filter(line -> !line.isBlank()).toList();
            var starterCards = IntStream.range(0, rows.size())
                .mapToObj(index -> readCard(rows.get(index), index + LEGACY_CARDS.size()))
                .toList();

            jdbc.execute("CREATE TABLE IF NOT EXISTS installed_card_sets (code varchar(40) PRIMARY KEY)");
            transaction.executeWithoutResult(status -> {
                int installed = jdbc.update(
                    "INSERT INTO installed_card_sets (code) VALUES (?) ON CONFLICT DO NOTHING", "FIRST_EDITION"
                );
                if (!users.existsByUsername("admin")) {
                    users.save(new UserAccount("admin", encoder.encode(password), "ADMIN"));
                }
                if (installed == 0) return;

                // Keep references in existing collections while retiring the original starter stock.
                cards.findAll().stream().filter(SeedData::isLegacyCard).forEach(Card::retire);
                packs.findAll().stream().filter(SeedData::isLegacyPack).forEach(Pack::retire);
                cards.saveAll(starterCards);
                packs.saveAll(List.of(
                    booster(PackCover.EMBER, "Three cards from First Edition.", 90, 3),
                    booster(PackCover.TIDE, "Four cards from First Edition.", 120, 4),
                    booster(PackCover.HOLLOW, "Five cards from First Edition.", 150, 5),
                    booster(PackCover.IRONWOOD, "Six cards from First Edition.", 180, 6)
                ));
            });
        };
    }

    private static Card readCard(String line, int artIndex) {
        String[] fields = line.split("\\|", 6);
        return new Card(fields[0], fields[1], Rarity.valueOf(fields[2]),
            Integer.parseInt(fields[3]), Integer.parseInt(fields[4]), fields[5], artIndex);
    }

    private static boolean isLegacyCard(Card card) {
        int index = card.getArtIndex();
        return index >= 0 && index < LEGACY_CARDS.size() && LEGACY_CARDS.get(index).equals(card.getName());
    }

    private static boolean isLegacyPack(Pack pack) {
        return (pack.getName().equals("Origins Pack") && pack.getPrice() == 100 && pack.getCardCount() == 3)
            || (pack.getName().equals("Explorer Pack") && pack.getPrice() == 160 && pack.getCardCount() == 5);
    }

    private static Pack booster(PackCover cover, String description, int price, int cardCount) {
        Pack pack = new Pack(cover.getLabel(), description, price, cardCount);
        pack.setCover(cover);
        return pack;
    }
}
