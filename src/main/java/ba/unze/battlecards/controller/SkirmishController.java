package ba.unze.battlecards.controller;

import ba.unze.battlecards.model.Card;
import ba.unze.battlecards.model.UserCard;
import ba.unze.battlecards.repository.CardRepository;
import ba.unze.battlecards.repository.UserCardRepository;
import ba.unze.battlecards.service.Skirmish;
import ba.unze.battlecards.service.Skirmish.Pick;
import ba.unze.battlecards.service.Skirmish.Stance;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.security.Principal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Controller
public class SkirmishController {
    public enum Rival {
        EMBER("Ember", List.of(new Slot(6, Stance.GUARD), new Slot(15, Stance.STRIKE), new Slot(20, Stance.STRIKE))),
        IRONWOOD("Ironwood", List.of(new Slot(54, Stance.GUARD), new Slot(60, Stance.GUARD), new Slot(65, Stance.BALANCED))),
        HOLLOW("Hollow", List.of(new Slot(36, Stance.BALANCED), new Slot(44, Stance.STRIKE), new Slot(50, Stance.BALANCED))),
        TIDE("Tide", List.of(new Slot(24, Stance.GUARD), new Slot(30, Stance.BALANCED), new Slot(34, Stance.STRIKE)));

        private final String label;
        private final List<Slot> slots;
        Rival(String label, List<Slot> slots) {
            this.label = label;
            this.slots = slots;
        }
        public String getLabel() { return label; }
    }

    private record Slot(int artIndex, Stance stance) {}
    private final UserCardRepository inventory;
    private final CardRepository cards;

    public SkirmishController(UserCardRepository inventory, CardRepository cards) {
        this.inventory = inventory;
        this.cards = cards;
    }

    @GetMapping("/skirmish")
    public String setup(@RequestParam(defaultValue = "EMBER") Rival rival, Principal principal, Model model) {
        var owned = ownedCards(principal);
        populate(model, rival, rivalTeam(rival), owned, List.of(), List.of());
        return "skirmish";
    }

    @PostMapping("/skirmish")
    public String play(@RequestParam Rival rival, @RequestParam List<Long> cardIds,
                       @RequestParam List<Stance> stances, Principal principal, Model model) {
        var owned = ownedCards(principal);
        var opposing = rivalTeam(rival);
        populate(model, rival, opposing, owned, cardIds, stances);
        try {
            if (cardIds.size() != Skirmish.TEAM_SIZE || stances.size() != Skirmish.TEAM_SIZE
                || stances.stream().anyMatch(Objects::isNull)) {
                throw new IllegalArgumentException("Choose a card and stance for each round.");
            }
            if (opposing.size() != Skirmish.TEAM_SIZE) {
                throw new IllegalArgumentException("This rival lineup is unavailable.");
            }
            List<Pick> lineup = new ArrayList<>(Skirmish.TEAM_SIZE);
            for (int index = 0; index < cardIds.size(); index++) {
                Long id = cardIds.get(index);
                Card card = owned.stream().filter(item -> item.getId().equals(id)).findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Choose active cards from your own collection."));
                lineup.add(new Pick(card, stances.get(index)));
            }
            model.addAttribute("result", Skirmish.play(lineup, opposing));
        } catch (IllegalArgumentException ex) {
            model.addAttribute("error", ex.getMessage());
        }
        return "skirmish";
    }

    private List<Card> ownedCards(Principal principal) {
        return inventory.findCollection(principal.getName()).stream().map(UserCard::getCard)
            .filter(card -> !card.isRetired()).toList();
    }

    private List<Pick> rivalTeam(Rival rival) {
        var catalogue = cards.findAll();
        var team = new ArrayList<Pick>(Skirmish.TEAM_SIZE);
        for (Slot slot : rival.slots) {
            var identity = ba.unze.battlecards.model.CardDesign.of(slot.artIndex);
            catalogue.stream().filter(card -> !card.isRetired() && card.getArtIndex() == slot.artIndex
                    && identity.name().equals(card.getName()))
                .findFirst().ifPresent(card -> team.add(new Pick(card, slot.stance)));
        }
        return List.copyOf(team);
    }

    private void populate(Model model, Rival rival, List<Pick> opponent, List<Card> owned,
                          List<Long> ids, List<Stance> stances) {
        model.addAttribute("page", "skirmish");
        model.addAttribute("selectedRival", rival);
        model.addAttribute("rivals", Rival.values());
        model.addAttribute("opponent", opponent);
        model.addAttribute("owned", owned);
        model.addAttribute("stances", Stance.values());
        model.addAttribute("chosenCards", ids);
        model.addAttribute("chosenStances", stances);
        model.addAttribute("teamSize", Skirmish.TEAM_SIZE);
        model.addAttribute("budget", Skirmish.BUDGET);
    }
}
