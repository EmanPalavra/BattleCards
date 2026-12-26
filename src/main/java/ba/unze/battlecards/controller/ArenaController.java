package ba.unze.battlecards.controller;

import ba.unze.battlecards.service.ArenaMatch;
import ba.unze.battlecards.service.ArenaService;
import ba.unze.battlecards.service.DeckService;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;

@Controller
@RequestMapping("/skirmish/arena")
public class ArenaController {
    private static final String SESSION_MATCH = "battlecards.arena.match";
    private final ArenaService arena;
    private final DeckService decks;

    public ArenaController(ArenaService arena, DeckService decks) {
        this.arena = arena;
        this.decks = decks;
    }

    @ModelAttribute("page")
    public String page() { return "arena"; }

    @GetMapping
    public String show(@RequestParam(required = false) Long deck, Principal principal, HttpSession session, Model model) {
        var current = match(session, principal.getName());
        model.addAttribute("match", current == null ? null : current.view());
        model.addAttribute("decks", decks.list(principal.getName()).stream().filter(DeckService.DeckView::ready).toList());
        model.addAttribute("selectedDeck", deck);
        model.addAttribute("rivals", ArenaService.Rival.values());
        model.addAttribute("coreMax", ArenaMatch.CORE);
        model.addAttribute("maxEnergy", ArenaMatch.MAX_ENERGY);
        return "arena";
    }

    @PostMapping("/start")
    public String start(@RequestParam long deckId, @RequestParam ArenaService.Rival rival, Principal principal,
                        HttpSession session, RedirectAttributes flash) {
        try {
            var current = match(session, principal.getName());
            if (current != null && current.view().isActive()) throw new IllegalArgumentException("Finish or concede your current duel before starting another.");
            var created = arena.start(principal.getName(), deckId, rival);
            session.setAttribute(SESSION_MATCH, new OwnedMatch(principal.getName(), created));
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/skirmish/arena";
    }

    @PostMapping("/action")
    public String action(@RequestParam String matchId, @RequestParam long revision, @RequestParam ArenaMatch.Action action,
                         @RequestParam(defaultValue = "-1") int lane, @RequestParam(defaultValue = "-1") int handIndex,
                         @RequestParam(defaultValue = "STRIKE") ArenaMatch.Stance stance, Principal principal,
                         HttpSession session, RedirectAttributes flash) {
        try {
            var current = match(session, principal.getName());
            if (current == null) throw new IllegalArgumentException("Start a duel first.");
            current.act(matchId, revision, action, lane, handIndex, stance);
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/skirmish/arena";
    }

    @PostMapping("/reset")
    public String reset(Principal principal, HttpSession session, RedirectAttributes flash) {
        var current = match(session, principal.getName());
        if (current != null && current.view().isActive()) flash.addFlashAttribute("error", "Concede the active duel first.");
        else session.removeAttribute(SESSION_MATCH);
        return "redirect:/skirmish/arena";
    }

    private ArenaMatch match(HttpSession session, String username) {
        Object stored = session.getAttribute(SESSION_MATCH);
        if (stored instanceof OwnedMatch owned && owned.username().equals(username)) return owned.match();
        return null;
    }

    private record OwnedMatch(String username, ArenaMatch match) {}
}
