package ba.unze.battlecards.controller;

import ba.unze.battlecards.model.ArenaDifficulty;
import ba.unze.battlecards.model.ArenaOutcome;
import ba.unze.battlecards.service.ArenaHistoryService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;
import java.util.UUID;

@Controller
@RequestMapping("/skirmish/arena/history")
public class ArenaHistoryController {
    private final ArenaHistoryService history;

    public ArenaHistoryController(ArenaHistoryService history) { this.history = history; }

    @ModelAttribute("page")
    public String page() { return "arena"; }

    @GetMapping
    public String list(@RequestParam(required = false) ArenaOutcome outcome,
                       @RequestParam(required = false) ArenaDifficulty difficulty,
                       @RequestParam(defaultValue = "0") int p, Principal principal, Model model) {
        String username = principal.getName();
        model.addAttribute("historyPage", history.history(username, outcome, difficulty, p));
        model.addAttribute("statistics", history.statistics(username));
        model.addAttribute("outcomes", List.of(ArenaOutcome.VICTORY, ArenaOutcome.DEFEAT, ArenaOutcome.DRAW));
        model.addAttribute("difficulties", ArenaDifficulty.values());
        model.addAttribute("selectedOutcome", outcome);
        model.addAttribute("selectedDifficulty", difficulty);
        return "arena-history";
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable UUID id, Principal principal, Model model) {
        model.addAttribute("battle", history.detail(principal.getName(), id));
        return "arena-history-detail";
    }
}
