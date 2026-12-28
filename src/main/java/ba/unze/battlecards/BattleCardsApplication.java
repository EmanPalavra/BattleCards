package ba.unze.battlecards;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import ba.unze.battlecards.config.ArenaRules;
@SpringBootApplication
@EnableConfigurationProperties(ArenaRules.class)
public class BattleCardsApplication {
    public static void main(String[] args) {
        SpringApplication.run(BattleCardsApplication.class, args);
    }
}
