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

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.IntStream;

@Configuration
public class SeedData {
    private static final String BOOSTER_DESCRIPTION = "Five cards from First Edition.";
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

            var starterCards = loadCards("starter-cards.txt", LEGACY_CARDS.size());
            var expansionCards = loadCards("expansion-cards.txt", Card.FIRST_EXPANSION_ART_INDEX);

            jdbc.execute("CREATE TABLE IF NOT EXISTS installed_card_sets (code varchar(40) PRIMARY KEY)");
            transaction.executeWithoutResult(status -> {
                boolean installFirstEdition = markInstalled(jdbc, "FIRST_EDITION");
                if (!users.existsByUsername("admin")) {
                    users.save(new UserAccount("admin", encoder.encode(password), "ADMIN"));
                }
                if (installFirstEdition) {
                    // Existing collections keep their references to retired Origins cards.
                    cards.findAll().stream().filter(SeedData::isLegacyCard).forEach(Card::retire);
                    packs.findAll().stream().filter(SeedData::isLegacyPack).forEach(Pack::retire);
                    cards.saveAll(starterCards);
                    packs.saveAll(List.of(
                        booster(PackCover.EMBER, 90),
                        booster(PackCover.TIDE, 120),
                        booster(PackCover.HOLLOW, 150),
                        booster(PackCover.IRONWOOD, 180)
                    ));
                }
                if (markInstalled(jdbc, "FIRST_EDITION_EXPANSION")) {
                    cards.saveAll(expansionCards);
                }
                if (markInstalled(jdbc, "FIRST_EDITION_FIVE_CARD_PACKS") && !installFirstEdition) {
                    packs.findAll().stream()
                        .filter(SeedData::isOriginalVariableSizeBooster)
                        .forEach(pack -> pack.update(pack.getName(), BOOSTER_DESCRIPTION, pack.getPrice(), 5));
                }
            });
        };
    }

    private static boolean markInstalled(JdbcTemplate jdbc, String setCode) {
        return jdbc.update("INSERT INTO installed_card_sets (code) VALUES (?) ON CONFLICT DO NOTHING", setCode) == 1;
    }

    private static List<Card> loadCards(String resource, int firstArtIndex) throws IOException {
        var rows = new ClassPathResource(resource).getContentAsString(StandardCharsets.UTF_8)
            .lines().filter(line -> !line.isBlank()).toList();
        return IntStream.range(0, rows.size())
            .mapToObj(index -> readCard(rows.get(index), firstArtIndex + index))
            .toList();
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

    private static boolean isOriginalVariableSizeBooster(Pack pack) {
        PackCover cover = pack.getCover();
        if (pack.isRetired() || !pack.getName().equals(cover.getLabel())) return false;

        return switch (cover) {
            case EMBER -> matchesBooster(pack, 3, 90, "Three cards from First Edition.");
            case TIDE -> matchesBooster(pack, 4, 120, "Four cards from First Edition.");
            case HOLLOW -> false;
            case IRONWOOD -> matchesBooster(pack, 6, 180, "Six cards from First Edition.");
        };
    }

    private static boolean matchesBooster(Pack pack, int size, int price, String description) {
        return pack.getCardCount() == size && pack.getPrice() == price && pack.getDescription().equals(description);
    }

    private static Pack booster(PackCover cover, int price) {
        Pack pack = new Pack(cover.getLabel(), BOOSTER_DESCRIPTION, price, 5);
        pack.setCover(cover);
        return pack;
    }
}
