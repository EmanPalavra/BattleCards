package ba.unze.battlecards.controller;
import ba.unze.battlecards.model.*;
import ba.unze.battlecards.repository.*;
import ba.unze.battlecards.service.CollectionService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import java.security.Principal;
import java.util.*;
import java.util.stream.Collectors;
@Controller
public class PlayerController {
    private final CardRepository cards;
    private final PackRepository packs;
    private final UserCardRepository inventory;
    private final PackOpeningRepository history;
    private final CollectionService collection;
    public PlayerController(CardRepository cards,PackRepository packs,UserCardRepository inventory,PackOpeningRepository history,CollectionService collection){
        this.cards=cards;this.packs=packs;this.inventory=inventory;this.history=history;this.collection=collection;
    }
    @GetMapping("/") public String dashboard(Principal principal,Model model){
        var owned=inventory.findCollection(principal.getName());
        var active = cards.findAll().stream().filter(card -> !card.isRetired()).toList();
        long total = active.size();
        long unique = owned.stream().filter(entry -> !entry.getCard().isRetired()).count();
        model.addAttribute("unique",unique);
        model.addAttribute("total",total);
        model.addAttribute("copies",owned.stream().mapToInt(UserCard::getQuantity).sum());
        model.addAttribute("percent",total==0?0:Math.round(100.0*unique/total));
        model.addAttribute("featured",active.stream().sorted(Comparator.comparing(Card::getRarity).reversed()).limit(3).toList());
        model.addAttribute("page","home");
        return "dashboard";
    }
    @GetMapping("/cards") public String catalog(@RequestParam(defaultValue="") String q,
                                                 @RequestParam(defaultValue="") String rarity,Principal principal,Model model){
        var owned=inventory.findCollection(principal.getName()).stream().collect(Collectors.toMap(u->u.getCard().getId(),UserCard::getQuantity));
        var filtered=cards.findAll().stream().filter(c -> !c.isRetired())
            .filter(c->c.getName().toLowerCase(Locale.ROOT).contains(q.toLowerCase(Locale.ROOT)))
            .filter(c->rarity.isBlank() || c.getRarity().name().equals(rarity))
            .sorted(Comparator.comparing(Card::getRarity).reversed().thenComparing(Card::getName)).toList();
        model.addAttribute("cards",filtered);model.addAttribute("owned",owned);model.addAttribute("q",q);model.addAttribute("selectedRarity",rarity);
        model.addAttribute("page","cards");
        return "catalog";
    }
    @GetMapping("/collection") public String collection(Principal principal,Model model){
        model.addAttribute("entries",inventory.findCollection(principal.getName()));model.addAttribute("page","collection");return "collection";
    }

    @GetMapping("/cards/compare")
    public String compare(@RequestParam(required = false) Long attacker,
                          @RequestParam(required = false) Long defender, Model model) {
        var available = cards.findAll().stream().filter(card -> !card.isRetired())
            .sorted(Comparator.comparing(Card::getName)).toList();
        model.addAttribute("cards", available);
        model.addAttribute("attackerId", attacker);
        model.addAttribute("defenderId", defender);
        model.addAttribute("page", "cards");
        if (attacker != null && defender != null) {
            Card attackCard = available.stream().filter(card -> card.getId().equals(attacker)).findFirst().orElse(null);
            Card defenseCard = available.stream().filter(card -> card.getId().equals(defender)).findFirst().orElse(null);
            if (attackCard != null && defenseCard != null) {
                int difference = attackCard.getAttack() - defenseCard.getDefense();
                model.addAttribute("attacker", attackCard);
                model.addAttribute("defender", defenseCard);
                model.addAttribute("difference", Math.abs(difference));
                model.addAttribute("result", difference > 0 ? "Attack breaks through"
                    : difference < 0 ? "Defense holds" : "Stalemate");
            } else {
                model.addAttribute("error", "Choose two cards from the current catalogue.");
            }
        }
        return "compare";
    }
    @GetMapping("/packs") public String packs(Model model){
        model.addAttribute("packs", packs.findAll().stream().filter(pack -> !pack.isRetired()).toList());
        model.addAttribute("page","packs");return "packs";
    }
    @PostMapping("/packs/daily-coins")
    public String claimDailyCoins(Principal principal, RedirectAttributes flash) {
        try {
            collection.claimDailyCoins(principal.getName());
            flash.addFlashAttribute("message", "250 coins added to your wallet.");
            flash.addFlashAttribute("coinsClaimed", true);
        } catch (ArithmeticException e) {
            flash.addFlashAttribute("error", "Your wallet cannot hold another 250 coins.");
        }
        return "redirect:/packs";
    }

    @PostMapping("/packs/{id}/open") public String open(@PathVariable long id,Principal principal,RedirectAttributes flash){
        try{
            var pack = packs.findById(id).orElseThrow(() -> new IllegalArgumentException("Paket ne postoji."));
            var drawn=collection.openPack(principal.getName(),id);
            flash.addFlashAttribute("drawn",drawn);
            flash.addFlashAttribute("openedPack", pack);
        }catch(IllegalArgumentException e){flash.addFlashAttribute("error",e.getMessage());}
        return "redirect:/packs";
    }
    @GetMapping("/history") public String history(Principal principal,Model model){
        model.addAttribute("openings",history.findByAccountUsernameOrderByOpenedAtDesc(principal.getName()));model.addAttribute("page","history");return "history";
    }
}
