package ba.unze.battlecards.controller;
import ba.unze.battlecards.dto.RegisterForm;
import ba.unze.battlecards.model.UserAccount;
import ba.unze.battlecards.repository.CardRepository;
import ba.unze.battlecards.repository.UserAccountRepository;
import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import java.security.Principal;
import java.util.Locale;
@Controller
public class AuthController {
    private final UserAccountRepository users;
    private final PasswordEncoder encoder;
    private final CardRepository cards;
    public AuthController(UserAccountRepository users, PasswordEncoder encoder, CardRepository cards) {
        this.users = users;
        this.encoder = encoder;
        this.cards = cards;
    }
    @GetMapping("/login") public String login(Principal principal, Model model) {
        if (principal != null) return "redirect:/";
        cards.findFirstByNameIgnoreCaseOrderByIdAsc("Moonwell Sovereign")
            .filter(card -> !card.isRetired()).ifPresent(card -> model.addAttribute("loginCard", card));
        return "login";
    }
    @GetMapping("/register") public String register(Model model){model.addAttribute("form",new RegisterForm());return "register";}
    @PostMapping("/register") public String register(@Valid @ModelAttribute("form") RegisterForm form,BindingResult errors){
        if(errors.hasErrors()) return "register";
        if(form.getPassword().getBytes(java.nio.charset.StandardCharsets.UTF_8).length>72){errors.rejectValue("password","length","Lozinka je preduga.");return "register";}
        String username=form.getUsername().toLowerCase(Locale.ROOT);
        if(users.existsByUsername(username)){errors.rejectValue("username","duplicate","Korisničko ime već postoji.");return "register";}
        try { users.saveAndFlush(new UserAccount(username,encoder.encode(form.getPassword()),"USER")); }
        catch(DataIntegrityViolationException e){errors.rejectValue("username","duplicate","Korisničko ime već postoji.");return "register";}
        return "redirect:/login?registered";
    }
}
