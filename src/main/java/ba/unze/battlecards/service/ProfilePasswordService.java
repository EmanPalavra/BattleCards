package ba.unze.battlecards.service;

import ba.unze.battlecards.repository.UserAccountRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.authentication.rememberme.PersistentTokenRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;

@Service
public class ProfilePasswordService {
    private final UserAccountRepository accounts;
    private final PasswordEncoder encoder;
    private final PersistentTokenRepository tokens;

    public ProfilePasswordService(UserAccountRepository accounts, PasswordEncoder encoder,
                                  PersistentTokenRepository tokens) {
        this.accounts = accounts;
        this.encoder = encoder;
        this.tokens = tokens;
    }

    @Transactional
    public void change(String username, String current, String password, String confirmation) {
        if (password == null || password.isBlank() || password.length() < 8
            || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("Use at least 8 characters (maximum 72 UTF-8 bytes).");
        }
        if (!password.equals(confirmation)) throw new IllegalArgumentException("New passwords do not match.");
        if (current == null || current.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("Current password is incorrect.");
        }
        // Re-read under the account lock so simultaneous requests cannot overwrite a newer password.
        var account = accounts.findForUpdate(username).orElseThrow();
        if (!encoder.matches(current, account.getPasswordHash())) {
            throw new IllegalArgumentException("Current password is incorrect.");
        }
        if (encoder.matches(password, account.getPasswordHash())) {
            throw new IllegalArgumentException("Choose a password different from your current one.");
        }
        account.changePasswordHash(encoder.encode(password));
        tokens.removeUserTokens(username);
    }
}