package ba.unze.battlecards.controller;

import ba.unze.battlecards.dto.CardForm;
import ba.unze.battlecards.dto.PackForm;
import ba.unze.battlecards.model.Card;
import ba.unze.battlecards.model.Pack;
import ba.unze.battlecards.model.PackCover;
import ba.unze.battlecards.repository.CardRepository;
import ba.unze.battlecards.repository.PackRepository;
import ba.unze.battlecards.repository.UserCardRepository;
import ba.unze.battlecards.service.PageSupport;
import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin")
public class AdminController {
    private final CardRepository cards;
    private final PackRepository packs;
    private final UserCardRepository inventory;

    public AdminController(CardRepository cards, PackRepository packs, UserCardRepository inventory) {
        this.cards = cards;
        this.packs = packs;
        this.inventory = inventory;
    }

    @ModelAttribute("page")
    public String page() {
        return "admin";
    }

    @GetMapping
    public String admin(@RequestParam(defaultValue = "") String q,
                        @RequestParam(defaultValue = "0") int p, Model model) {
        String query = q.strip();
        if (query.length() > 80) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        var result = PageSupport.fetch(p, 25,
            pageable -> cards.search(query.toLowerCase(java.util.Locale.ROOT), "", "", true, pageable));
        model.addAttribute("cards", result.getContent());
        model.addAttribute("cardPage", result);
        model.addAttribute("q", query);
        model.addAttribute("packs", packs.findAll());
        return "admin";
    }

    @GetMapping("/cards/new")
    public String newCard(Model model) {
        model.addAttribute("form", CardForm.defaults());
        return cardForm(model, null);
    }

    @GetMapping("/cards/{id}/edit")
    public String editCard(@PathVariable long id, Model model) {
        model.addAttribute("form", new CardForm(requireCard(id)));
        return cardForm(model, id);
    }

    @PostMapping("/cards")
    public String createCard(@Valid @ModelAttribute("form") CardForm form, BindingResult errors,
                             Model model, RedirectAttributes flash) {
        if (errors.hasErrors()) {
            return cardForm(model, null);
        }
        cards.save(form.toCard());
        flash.addFlashAttribute("message", "Kartica je dodana.");
        return "redirect:/admin";
    }

    @PutMapping("/cards/{id}")
    public String updateCard(@PathVariable long id, @Valid @ModelAttribute("form") CardForm form,
                             BindingResult errors, Model model, RedirectAttributes flash) {
        if (errors.hasErrors()) {
            return cardForm(model, id);
        }
        Card card = requireCard(id);
        form.apply(card);
        cards.save(card);
        flash.addFlashAttribute("message", "Kartica je izmijenjena.");
        return "redirect:/admin";
    }

    @DeleteMapping("/cards/{id}")
    public String deleteCard(@PathVariable long id, RedirectAttributes flash) {
        Card card = requireCard(id);
        // Brisanje kartice bi uklonilo podatak koji je još dio nečije kolekcije.
        if (inventory.existsByCardId(id)) {
            flash.addFlashAttribute("error", "Kartica se ne može obrisati jer postoji u kolekcijama.");
            return "redirect:/admin";
        }
        try {
            cards.delete(card);
            flash.addFlashAttribute("message", "Kartica je obrisana.");
        } catch (DataIntegrityViolationException e) {
            flash.addFlashAttribute("error", "Kartica se koristi i ne može se obrisati.");
        }
        return "redirect:/admin";
    }

    @GetMapping("/packs/new")
    public String newPack(Model model) {
        model.addAttribute("form", PackForm.defaults());
        return packForm(model, null);
    }

    @GetMapping("/packs/{id}/edit")
    public String editPack(@PathVariable long id, Model model) {
        model.addAttribute("form", new PackForm(requirePack(id)));
        return packForm(model, id);
    }

    @PostMapping("/packs")
    public String createPack(@Valid @ModelAttribute("form") PackForm form, BindingResult errors,
                             Model model, RedirectAttributes flash) {
        if (errors.hasErrors()) {
            return packForm(model, null);
        }
        packs.save(form.toPack());
        flash.addFlashAttribute("message", "Paket je dodan.");
        return "redirect:/admin";
    }

    @PutMapping("/packs/{id}")
    public String updatePack(@PathVariable long id, @Valid @ModelAttribute("form") PackForm form,
                             BindingResult errors, Model model, RedirectAttributes flash) {
        if (errors.hasErrors()) {
            return packForm(model, id);
        }
        Pack pack = requirePack(id);
        form.apply(pack);
        packs.save(pack);
        flash.addFlashAttribute("message", "Paket je izmijenjen.");
        return "redirect:/admin";
    }

    @DeleteMapping("/packs/{id}")
    public String deletePack(@PathVariable long id, RedirectAttributes flash) {
        packs.delete(requirePack(id));
        flash.addFlashAttribute("message", "Paket je obrisan.");
        return "redirect:/admin";
    }

    private Card requireCard(long id) {
        return cards.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private Pack requirePack(long id) {
        return packs.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private String cardForm(Model model, Long id) {
        model.addAttribute("recordId", id);
        model.addAttribute("lastArtIndex", Card.LAST_MAJOR_EXPANSION_ART_INDEX);
        return "card-form";
    }

    private String packForm(Model model, Long id) {
        model.addAttribute("recordId", id);
        model.addAttribute("covers", PackCover.values());
        return "pack-form";
    }
}
