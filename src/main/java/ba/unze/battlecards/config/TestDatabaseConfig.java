package ba.unze.battlecards.config;

import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;

@Configuration
@Profile("test")
class TestDatabaseConfig {
    @Bean
    static BeanFactoryPostProcessor testDatabaseGuard(Environment environment) {
        return factory -> {
            // Fail before Flyway or Hibernate can write to a development database.
            validate(environment.getRequiredProperty("spring.datasource.url"));
            String flywayUrl = environment.getProperty("spring.flyway.url");
            if (flywayUrl != null) validate(flywayUrl);
        };
    }

    private static void validate(String url) {
        if (!url.matches("jdbc:postgresql://[^/]+/[^/?]+_test(?:\\?.*)?")) {
            throw new IllegalStateException("Test profile requires a PostgreSQL database whose name ends in _test.");
        }
    }
}
