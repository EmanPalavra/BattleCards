package ba.unze.battlecards.controller;
import ba.unze.battlecards.model.*;
import ba.unze.battlecards.repository.*;
import ba.unze.battlecards.service.CollectionService;
import ba.unze.battlecards.service.BoosterDraw;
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
    private final BoosterDraw boosterDraw;
    public PlayerController(CardRepository cards,PackRepository packs,UserCardRepository inventory,
                            PackOpeningRepository history,CollectionService collection,BoosterDraw boosterDraw){
        this.cards=cards;this.packs=packs;this.inventory=inventory;this.history=history;this.collection=collection;
        this.boosterDraw=boosterDraw;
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
        model.addAttribute("featuredPacks", packs.findAll().stream()
            .filter(pack -> !pack.isRetired())
            .sorted(Comparator.comparing(Pack::getCover).thenComparing(Pack::getId))
            .limit(4).toList());
        model.addAttribute("featuredCards", active.stream()
            .sorted(Comparator.comparing(Card::getRarity).reversed().thenComparing(Card::getName))
            .limit(4).toList());
        model.addAttribute("page","home");
        return "dashboard";
    }
    @GetMapping("/cards")
    public String catalog(@RequestParam(defaultValue = "") String q,
                          @RequestParam(defaultValue = "") String rarity,
                          @RequestParam(defaultValue = "") String element, Principal principal, Model model) {
        var owned = inventory.findCollection(principal.getName()).stream()
            .collect(Collectors.toMap(entry -> entry.getCard().getId(), UserCard::getQuantity));
        var active = cards.findAll().stream().filter(card -> !card.isRetired()).toList();
        var elements = active.stream().collect(Collectors.toMap(Card::getElementFamilyKey,
            Card::getElementFamilyLabel, (first, ignored) -> first, TreeMap::new));
        String query = q.strip().toLowerCase(Locale.ROOT);
        String selectedElement = Card.elementFamilyKey(element);
        var filtered = active.stream()
            .filter(card -> card.getName().toLowerCase(Locale.ROOT).contains(query))
            .filter(card -> rarity.isBlank() || card.getRarity().name().equals(rarity))
            .filter(card -> selectedElement.isEmpty() || card.getElementFamilyKey().equals(selectedElement))
            .sorted(Comparator.comparing(Card::getRarity).reversed().thenComparing(Card::getName)).toList();
        model.addAttribute("cards", filtered);
        model.addAttribute("owned", owned);
        model.addAttribute("q", q);
        model.addAttribute("selectedRarity", rarity);
        model.addAttribute("selectedElement", selectedElement);
        model.addAttribute("elements", elements);
        model.addAttribute("page", "cards");
        return "catalog";
    }
    @GetMapping("/collection") public String collection(
            @ModelAttribute(value = "currentUser", binding = false) UserAccount user, Model model){
        var entries = inventory.findCollection(user.getUsername());
        var catalogue = cards.findAll();
        model.addAttribute("entries", entries);
        model.addAttribute("album", collectionAlbum(entries, catalogue));
        model.addAttribute("milestones", collection.milestones(user, entries.stream().map(UserCard::getCard).toList(), catalogue));
        model.addAttribute("page","collection");
        return "collection";
    }

    private List<AlbumSet> collectionAlbum(List<UserCard> entries, List<Card> catalogue) {
        var quantities = entries.stream().collect(Collectors.toMap(entry -> entry.getCard().getId(), UserCard::getQuantity));
        Map<Long, List<Pack>> packSources = new HashMap<>();
        var available = packs.findAll().stream().filter(pack -> !pack.isRetired())
            .sorted(Comparator.comparing(Pack::getCover).thenComparing(Pack::getName)).toList();
        for (Pack pack : available) {
            var pool = boosterDraw.pool(pack.getCover(), catalogue);
            if (pack.getCardCount() < 1 || !pool.missingTiers(pack.getCardCount()).isEmpty()) continue;
            for (var entry : pool.getEntries()) {
                Card card = entry.card();
                if (quantities.containsKey(card.getId()) || (pack.getCardCount() == 1 && card.getRarity() == Rarity.COMMON)) continue;
                packSources.computeIfAbsent(card.getId(), ignored -> new ArrayList<>()).add(pack);
            }
        }

        var bySet = catalogue.stream()
            .filter(card -> !card.isRetired() || quantities.containsKey(card.getId()))
            .sorted(Comparator.comparingInt(Card::getArtIndex).thenComparing(Card::getName))
            .collect(Collectors.groupingBy(Card::getSetCode, TreeMap::new, Collectors.mapping(
                card -> new AlbumCard(card, quantities.getOrDefault(card.getId(), 0), packSources.getOrDefault(card.getId(), List.of())),
                Collectors.toList())));
        return bySet.entrySet().stream().map(set -> new AlbumSet(set.getKey(), set.getValue())).toList();
    }

    public record AlbumCard(Card card, int quantity, List<Pack> sources) {}

    public record AlbumSet(String code, List<AlbumCard> cards) {
        public String getName() {
            return switch (code) {
                case "FE" -> "First Edition";
                case "FE-X" -> "First Edition Expansion";
                case "OR" -> "Origins";
                default -> code;
            };
        }

        public long getCollected() { return cards.stream().filter(entry -> entry.quantity() > 0).count(); }
        public boolean isArchived() { return cards.stream().allMatch(entry -> entry.card().isRetired()); }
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
        var available = packs.findAll().stream().filter(pack -> !pack.isRetired()).toList();
        var catalogue = cards.findAll();
        model.addAttribute("packs", available);
        model.addAttribute("previewCards", catalogue.stream().filter(card -> !card.isRetired()).toList());
        model.addAttribute("pools", available.stream().collect(Collectors.toMap(
            Pack::getId, pack -> boosterDraw.pool(pack.getCover(), catalogue))));
        model.addAttribute("premiumOdds", boosterDraw.getOdds());
        model.addAttribute("purchaseKey", UUID.randomUUID());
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

    @PostMapping("/packs/{id}/open") public String open(@PathVariable long id, @RequestParam UUID purchaseKey,
                                                      Principal principal,RedirectAttributes flash){
        try{
            var pack = packs.findById(id).orElseThrow(() -> new IllegalArgumentException("Paket ne postoji."));
            var opening=collection.openPack(principal.getName(),id,purchaseKey);
            flash.addFlashAttribute("opening",opening);
            flash.addFlashAttribute("openedPack", pack);
        }catch(IllegalArgumentException e){flash.addFlashAttribute("error",e.getMessage());}
        return "redirect:/packs";
    }
    @GetMapping("/history") public String history(Principal principal,Model model){
        model.addAttribute("openings",history.findByAccountUsernameOrderByOpenedAtDesc(principal.getName()));model.addAttribute("page","history");return "history";
    }
}
