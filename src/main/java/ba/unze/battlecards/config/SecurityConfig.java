package ba.unze.battlecards.config;
import ba.unze.battlecards.repository.UserAccountRepository;
import java.time.Duration;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.session.SessionRegistryImpl;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.rememberme.JdbcTokenRepositoryImpl;
import org.springframework.security.web.authentication.rememberme.PersistentTokenRepository;
import org.springframework.security.web.session.HttpSessionEventPublisher;
@Configuration
public class SecurityConfig {
    @Bean PasswordEncoder passwordEncoder(){return new BCryptPasswordEncoder();}
    @Bean UserDetailsService userDetailsService(UserAccountRepository accounts){
        return username -> accounts.findByUsername(username.toLowerCase(java.util.Locale.ROOT))
            .map(a -> User.withUsername(a.getUsername()).password(a.getPasswordHash()).roles(a.getRole()).build())
            .orElseThrow(() -> new UsernameNotFoundException("Korisnik nije pronađen"));
    }
    @Bean PersistentTokenRepository rememberMeTokens(JdbcTemplate jdbc) {
        var repository = new JdbcTokenRepositoryImpl();
        repository.setJdbcTemplate(jdbc);
        return repository;
    }

    @Bean SessionRegistry sessionRegistry() { return new SessionRegistryImpl(); }
    @Bean HttpSessionEventPublisher sessionEventPublisher() { return new HttpSessionEventPublisher(); }

    @Bean SecurityFilterChain securityFilterChain(HttpSecurity http, PersistentTokenRepository rememberMeTokens,
                                             SessionRegistry sessions)
            throws Exception {
        http.authorizeHttpRequests(auth -> auth
            .requestMatchers("/login","/register","/css/**","/js/**","/images/**","/error").permitAll()
            .requestMatchers("/admin/**").hasRole("ADMIN")
            .anyRequest().authenticated())
            .formLogin(login -> login.loginPage("/login").defaultSuccessUrl("/",true).permitAll())
            .rememberMe(remember -> remember.tokenRepository(rememberMeTokens)
                .tokenValiditySeconds(Math.toIntExact(Duration.ofDays(30).toSeconds())))
            .sessionManagement(session -> session.maximumSessions(-1).sessionRegistry(sessions)
                .expiredUrl("/login?sessionExpired"))
            .logout(logout -> logout.logoutSuccessUrl("/login?logout"));
        return http.build();
    }
}
