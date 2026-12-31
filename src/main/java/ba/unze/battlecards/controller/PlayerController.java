package ba.unze.battlecards.controller;

import ba.unze.battlecards.model.UserAccount;
import ba.unze.battlecards.service.CatalogueService;
import ba.unze.battlecards.service.CollectionAlbumService;
import ba.unze.battlecards.service.CollectionService;
import ba.unze.battlecards.service.OpeningHistoryService;
import ba.unze.battlecards.service.PackShopService;
import ba.unze.battlecards.service.PlayerOverviewService;
import jakarta.validation.constraints.Size;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import java.security.Principal;
import java.util.UUID;

@Controller
@Validated
public class PlayerController {
    private final PlayerOverviewService overview;
    private final CatalogueService catalogue;
    private final CollectionAlbumService albums;
    private final PackShopService shop;
    private final CollectionService collection;
    private final OpeningHistoryService history;

    public PlayerController(PlayerOverviewService overview, CatalogueService catalogue,
                            CollectionAlbumService albums, PackShopService shop, CollectionService collection,
                            OpeningHistoryService history) {
        this.overview = overview;
        this.catalogue = catalogue;
        this.albums = albums;
        this.shop = shop;
        this.collection = collection;
        this.history = history;
    }

    @GetMapping("/")
    public String dashboard(Principal principal, Model model) {
        var data = overview.overview(principal.getName());
        model.addAttribute("unique", data.unique());
        model.addAttribute("total", data.total());
        model.addAttribute("copies", data.copies());
        model.addAttribute("percent", data.percent());
        model.addAttribute("featuredPacks", data.featuredPacks());
        model.addAttribute("featuredCards", data.featuredCards());
        model.addAttribute("page", "home");
        return "dashboard";
    }

    @GetMapping("/cards")
    public String catalog(@RequestParam(defaultValue = "") @Size(max = 80) String q,
                          @RequestParam(defaultValue = "") @Size(max = 20) String rarity,
                          @RequestParam(defaultValue = "") @Size(max = 30) String element,
                          @RequestParam(defaultValue = "") @Size(max = 10) String type,
                          @RequestParam(defaultValue = "0") int p, Principal principal, Model model) {
        var data = catalogue.catalogue(principal.getName(), q, rarity, element, type, p);
        model.addAttribute("cards", data.page().getContent());
        model.addAttribute("cardPage", data.page());
        model.addAttribute("owned", data.owned());
        model.addAttribute("q", data.query());
        model.addAttribute("selectedRarity", data.rarity());
        model.addAttribute("selectedElement", data.element());
        model.addAttribute("selectedType", data.type());
        model.addAttribute("elements", data.elements());
        model.addAttribute("page", "cards");
        return "catalog";
    }

    @GetMapping("/collection")
    public String collection(@ModelAttribute(value = "currentUser", binding = false) UserAccount user, Model model) {
        var data = albums.album(user);
        model.addAttribute("entries", data.entries());
        model.addAttribute("album", data.sets());
        model.addAttribute("milestones", data.milestones());
        model.addAttribute("page", "collection");
        return "collection";
    }

    @GetMapping("/cards/compare")
    public String compare(@RequestParam(required = false) Long attacker,
                          @RequestParam(required = false) Long defender, Model model) {
        var data = catalogue.comparison(attacker, defender);
        model.addAttribute("cards", data.cards());
        model.addAttribute("attackerId", attacker);
        model.addAttribute("defenderId", defender);
        model.addAttribute("attacker", data.attacker());
        model.addAttribute("defender", data.defender());
        model.addAttribute("difference", data.difference());
        model.addAttribute("result", data.result());
        model.addAttribute("error", data.error());
        model.addAttribute("page", "cards");
        return "compare";
    }

    @GetMapping("/packs")
    public String packs(Model model) {
        var data = shop.shop();
        model.addAttribute("packs", data.packs());
        model.addAttribute("firstEditionPacks", data.packs().stream().filter(pack -> !pack.getCover().isExpansion()).toList());
        model.addAttribute("expansionPacks", data.packs().stream().filter(pack -> pack.getCover().isExpansion()).toList());
        model.addAttribute("pools", data.pools());
        model.addAttribute("premiumOdds", data.premiumOdds());
        model.addAttribute("purchaseKey", data.purchaseKey());
        model.addAttribute("page", "packs");
        return "packs";
    }

    @GetMapping(value = "/packs", headers = "X-BattleCards-Fragment=shop-update")
    public String packUpdate(Model model) {
        var data = shop.shop();
        model.addAttribute("packs", data.packs());
        model.addAttribute("pools", data.pools());
        model.addAttribute("purchaseKey", data.purchaseKey());
        return "pack-update";
    }

    @GetMapping("/packs/cards/{id}/preview")
    public String packCardPreview(@PathVariable long id, Model model) {
        model.addAttribute("card", shop.preview(id));
        return "pack-card-preview";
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

    @PostMapping("/packs/{id}/open")
    public String open(@PathVariable long id, @RequestParam UUID purchaseKey,
                       Principal principal, RedirectAttributes flash) {
        try {
            var pack = shop.requirePack(id);
            var opening = collection.openPack(principal.getName(), id, purchaseKey);
            flash.addFlashAttribute("opening", opening);
            flash.addFlashAttribute("openedPack", pack);
        } catch (IllegalArgumentException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/packs";
    }

    @GetMapping("/history")
    public String history(@RequestParam(defaultValue = "0") int p, Principal principal, Model model) {
        var result = history.history(principal.getName(), p);
        model.addAttribute("openings", result.getContent());
        model.addAttribute("historyPage", result);
        model.addAttribute("page", "history");
        return "history";
    }
}
