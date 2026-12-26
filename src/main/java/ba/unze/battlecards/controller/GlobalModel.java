package ba.unze.battlecards.controller;

import ba.unze.battlecards.model.Rarity;
import ba.unze.battlecards.model.UserAccount;
import ba.unze.battlecards.repository.UserAccountRepository;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.security.Principal;

@ControllerAdvice
public class GlobalModel {
    private final UserAccountRepository accounts;

    public GlobalModel(UserAccountRepository accounts) {
        this.accounts = accounts;
    }

    @ModelAttribute("currentUser")
    public UserAccount currentUser(Principal principal) {
        if (principal == null) return null;
        return accounts.findByUsername(principal.getName()).orElse(null);
    }

    @ModelAttribute("rarities")
    public Rarity[] rarities() {
        return Rarity.values();
    }
}
