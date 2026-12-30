package ba.unze.battlecards.controller;

import ba.unze.battlecards.dto.DeckForm;
import ba.unze.battlecards.service.DeckService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;

@Controller
@RequestMapping("/decks")
public class DeckController {
    private final DeckService decks;

    public DeckController(DeckService decks) {
        this.decks = decks;
    }

    @ModelAttribute("page")
    public String page() { return "decks"; }

    @InitBinder("form")
    void bindDeckForm(WebDataBinder binder) {
        binder.setAllowedFields("name", "counts[*]");
    }

    @GetMapping
    public String list(Principal principal, Model model) {
        model.addAttribute("decks", decks.list(principal.getName()));
        return "decks";
    }

    @GetMapping("/new")
    public String create(Principal principal, Model model) {
        var form = new DeckForm();
        model.addAttribute("form", form);
        return editor(principal, model, null, form);
    }

    @GetMapping("/{id}/edit")
    public String edit(@PathVariable long id, Principal principal, Model model) {
        var form = decks.form(principal.getName(), id);
        model.addAttribute("form", form);
        return editor(principal, model, id, form);
    }

    @PostMapping
    public String save(@Valid @ModelAttribute("form") DeckForm form, BindingResult errors, Principal principal,
                       Model model, RedirectAttributes flash) {
        return saveForm(null, form, errors, principal, model, flash);
    }

    @PutMapping("/{id}")
    public String update(@PathVariable long id, @Valid @ModelAttribute("form") DeckForm form, BindingResult errors,
                         Principal principal, Model model, RedirectAttributes flash) {
        // Check ownership even if binding fails.
        decks.form(principal.getName(), id);
        return saveForm(id, form, errors, principal, model, flash);
    }

    @DeleteMapping("/{id}")
    public String delete(@PathVariable long id, Principal principal, RedirectAttributes flash) {
        decks.delete(principal.getName(), id);
        flash.addFlashAttribute("message", "Deck deleted.");
        return "redirect:/decks";
    }

    private String saveForm(Long id, DeckForm form, BindingResult errors, Principal principal, Model model, RedirectAttributes flash) {
        if (!errors.hasErrors()) {
            try {
                decks.save(principal.getName(), id, form);
                flash.addFlashAttribute("message", "Deck saved.");
                return "redirect:/decks";
            } catch (IllegalArgumentException ex) {
                errors.reject("deck.invalid", ex.getMessage());
            }
        }
        return editor(principal, model, id, form);
    }

    private String editor(Principal principal, Model model, Long id, DeckForm form) {
        model.addAttribute("recordId", id);
        model.addAttribute("owned", decks.choices(principal.getName(), form.getCounts() == null ? java.util.Map.of() : form.getCounts()));
        model.addAttribute("minCards", DeckService.MIN_CARDS);
        model.addAttribute("maxCards", DeckService.MAX_CARDS);
        model.addAttribute("standardMinCards", DeckService.STANDARD_MIN_CARDS);
        return "deck-form";
    }
}
