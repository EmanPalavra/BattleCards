package ba.unze.battlecards.controller;

import ba.unze.battlecards.config.ArenaRules;
import ba.unze.battlecards.model.ArenaDifficulty;
import ba.unze.battlecards.service.ArenaHistoryService;
import ba.unze.battlecards.service.ArenaMatch;
import ba.unze.battlecards.service.ArenaService;
import ba.unze.battlecards.service.DeckService;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.WebUtils;

import java.security.Principal;
import java.util.LinkedHashMap;
import java.util.Map;

@Controller
@RequestMapping("/skirmish/arena")
public class ArenaController {
    private static final String SESSION_MATCH = "battlecards.arena.match";
    private final ArenaService arena;
    private final DeckService decks;
    private final ArenaHistoryService history;
    private final ArenaRules rules;

    public ArenaController(ArenaService arena, DeckService decks, ArenaHistoryService history, ArenaRules rules) {
        this.arena = arena;
        this.decks = decks;
        this.history = history;
        this.rules = rules;
    }

    @ModelAttribute("page")
    public String page() { return "arena"; }

    @GetMapping
    public String show(@RequestParam(required = false) Long deck, Principal principal, HttpSession session, Model model) {
        var current = match(session, principal.getName());
        var completion = current == null ? null : current.completion();
        // If a response was interrupted after the final action, retrying is safe because completion is idempotent.
        model.addAttribute("completed", completion == null ? null : history.complete(principal.getName(), completion));
        model.addAttribute("match", current == null ? null : current.view());
        model.addAttribute("decks", current == null ? decks.list(principal.getName()).stream().filter(DeckService.DeckView::ready).toList() : java.util.List.of());
        model.addAttribute("selectedDeck", deck);
        model.addAttribute("rivals", ArenaService.Rival.values());
        model.addAttribute("difficulties", ArenaDifficulty.values());
        var rewards = new LinkedHashMap<ArenaDifficulty, Integer>();
        for (var difficulty : ArenaDifficulty.values()) rewards.put(difficulty, history.configuredReward(difficulty));
        model.addAttribute("rewards", rewards);
        model.addAttribute("remaining", history.remainingToday(principal.getName()));
        model.addAttribute("rules", rules);
        model.addAttribute("minDeckCards", DeckService.MIN_CARDS);
        model.addAttribute("maxDeckCards", DeckService.MAX_CARDS);
        return "arena";
    }

    @GetMapping(headers = "X-BattleCards-Fragment=arena-update")
    public String update(@RequestParam(required = false) Long deck, Principal principal, HttpSession session, Model model) {
        show(deck, principal, session, model);
        return "arena-update";
    }

    @PostMapping("/start")
    public String start(@RequestParam long deckId, @RequestParam ArenaService.Rival rival,
                        @RequestParam(defaultValue = "NORMAL") ArenaDifficulty difficulty, Principal principal,
                        HttpSession session, RedirectAttributes flash) {
        try {
            synchronized (WebUtils.getSessionMutex(session)) {
                var current = match(session, principal.getName());
                if (current != null && current.view().isActive()) throw new IllegalArgumentException("Finish or surrender your current duel before starting another.");
                if (current != null) history.complete(principal.getName(), current.completion());
                var created = arena.start(principal.getName(), deckId, rival, difficulty);
                session.setAttribute(SESSION_MATCH, new OwnedMatch(principal.getName(), created));
            }
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/skirmish/arena";
    }

    @PostMapping("/action")
    public String action(@RequestParam Map<String, String> fields, Principal principal,
                         HttpSession session, RedirectAttributes flash) {
        try {
            // Blank optional fields are normal for actions that do not use every zone or card index.
            String matchId = fields.get("matchId");
            long revision;
            ArenaMatch.Action action;
            ArenaMatch.Stance stance;
            int lane, target, handIndex;
            try {
                if (matchId == null || matchId.isBlank()) throw new IllegalArgumentException();
                revision = Long.parseLong(fields.getOrDefault("revision", ""));
                action = ArenaMatch.Action.valueOf(fields.getOrDefault("action", ""));
                String position = fields.getOrDefault("stance", "STRIKE");
                stance = ArenaMatch.Stance.valueOf(position.isBlank() ? "STRIKE" : position);
                lane = optionalIndex(fields.get("lane"));
                target = optionalIndex(fields.get("target"));
                handIndex = optionalIndex(fields.get("handIndex"));
            } catch (IllegalArgumentException ex) {
                throw new IllegalArgumentException("Invalid battle action. Select a card or field again.");
            }
            synchronized (WebUtils.getSessionMutex(session)) {
                var current = match(session, principal.getName());
                if (current == null) throw new IllegalArgumentException("Start a duel first.");
                current.act(matchId, revision, action, lane, target, handIndex, stance);
                if (current.completion() != null) history.complete(principal.getName(), current.completion());
            }
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/skirmish/arena";
    }

    private static int optionalIndex(String value) {
        return value == null || value.isBlank() ? -1 : Integer.parseInt(value);
    }

    @PostMapping("/reset")
    public String reset(Principal principal, HttpSession session, RedirectAttributes flash) {
        synchronized (WebUtils.getSessionMutex(session)) {
            var current = match(session, principal.getName());
            if (current != null && current.view().isActive()) flash.addFlashAttribute("error", "Surrender the active duel first.");
            else {
                if (current != null) history.complete(principal.getName(), current.completion());
                session.removeAttribute(SESSION_MATCH);
            }
        }
        return "redirect:/skirmish/arena";
    }

    private ArenaMatch match(HttpSession session, String username) {
        Object stored = session.getAttribute(SESSION_MATCH);
        if (stored instanceof OwnedMatch owned && owned.username().equals(username)) return owned.match();
        return null;
    }

    private record OwnedMatch(String username, ArenaMatch match) {}
}
