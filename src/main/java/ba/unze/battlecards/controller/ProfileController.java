package ba.unze.battlecards.controller;

import ba.unze.battlecards.model.UserAccount;
import ba.unze.battlecards.service.ProfileAvatarService;
import ba.unze.battlecards.service.ProfileFavoritesService;
import ba.unze.battlecards.service.PlayerProfileService;
import ba.unze.battlecards.service.ProfilePasswordService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.logout.CookieClearingLogoutHandler;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.security.Principal;
import java.util.List;

@Controller
public class ProfileController {
    private final ProfileAvatarService avatars;
    private final ProfileFavoritesService favorites;
    private final PlayerProfileService profiles;
    private final ProfilePasswordService passwords;
    private final SessionRegistry sessions;

    public ProfileController(ProfileAvatarService avatars, ProfileFavoritesService favorites,
                             PlayerProfileService profiles, ProfilePasswordService passwords, SessionRegistry sessions) {
        this.avatars = avatars;
        this.favorites = favorites;
        this.profiles = profiles;
        this.passwords = passwords;
        this.sessions = sessions;
    }

    @GetMapping("/profile")
    public String profile(Principal principal, Model model) {
        model.addAttribute("page", "profile");
        model.addAttribute("showcase", favorites.showcase(principal.getName()));
        model.addAttribute("favoriteLimit", ProfileFavoritesService.LIMIT);
        model.addAttribute("profile", profiles.profile(principal.getName()));
        return "profile";
    }

    @GetMapping("/profile/settings")
    public String settings(Model model) {
        model.addAttribute("page", "settings");
        return "profile-settings";
    }

    @GetMapping("/leaderboard")
    public String leaderboard(Principal principal, @RequestParam(defaultValue = "") String q,
                              @RequestParam(defaultValue = "0") int p, Model model) {
        model.addAttribute("page", "leaderboard");
        model.addAttribute("board", profiles.leaderboard(principal.getName(), q, p));
        return "leaderboard";
    }

    @PostMapping("/profile/password")
    public String changePassword(Authentication authentication, HttpServletRequest request, HttpServletResponse response,
                                 @RequestParam(defaultValue = "") String currentPassword,
                                 @RequestParam(defaultValue = "") String newPassword,
                                 @RequestParam(defaultValue = "") String confirmPassword, RedirectAttributes flash) {
        String username = authentication.getName();
        try {
            passwords.change(username, currentPassword, newPassword, confirmPassword);
        } catch (IllegalArgumentException e) {
            flash.addFlashAttribute("passwordError", e.getMessage());
            return "redirect:/profile/settings#security";
        }
        // A changed password revokes remembered logins and expires the account's registered sessions.
        for (Object principal : sessions.getAllPrincipals()) {
            if (principal instanceof UserDetails details && details.getUsername().equals(username)) {
                sessions.getAllSessions(principal, false).forEach(info -> info.expireNow());
            }
        }
        new CookieClearingLogoutHandler("remember-me", "JSESSIONID").logout(request, response, authentication);
        new SecurityContextLogoutHandler().logout(request, response, authentication);
        return "redirect:/login?passwordChanged";
    }

    @PostMapping("/profile/favorites")
    public String saveFavorites(Principal principal, @RequestParam(name = "cardIds", required = false) List<Long> ids,
                                RedirectAttributes flash) {
        try {
            favorites.save(principal.getName(), ids == null ? List.of() : ids);
            flash.addFlashAttribute("message", "Favorite cards saved.");
            flash.addFlashAttribute("favoritesSaved", true);
        } catch (IllegalArgumentException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/profile";
    }

    @GetMapping(value = "/profile/avatar", produces = MediaType.IMAGE_JPEG_VALUE)
    public ResponseEntity<byte[]> avatar(@ModelAttribute(value = "currentUser", binding = false) UserAccount user) {
        if (!user.hasAvatar()) return ResponseEntity.notFound().cacheControl(CacheControl.noStore()).build();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .contentType(MediaType.IMAGE_JPEG).body(user.getAvatar());
    }

    @PostMapping(value = "/profile/avatar", consumes = {"image/jpeg", "image/png", "application/octet-stream"})
    public ResponseEntity<String> upload(Principal principal, HttpServletRequest request) throws IOException {
        byte[] encoded = request.getInputStream().readNBytes(ProfileAvatarService.MAX_UPLOAD_BYTES + 1);
        if (encoded.length > ProfileAvatarService.MAX_UPLOAD_BYTES) {
            return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).body("Choose an image of 5 MB or less.");
        }
        try {
            avatars.save(principal.getName(), encoded);
            return ResponseEntity.noContent().build();
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    @PostMapping("/profile/avatar/remove")
    public String remove(Principal principal, RedirectAttributes flash) {
        avatars.remove(principal.getName());
        flash.addFlashAttribute("message", "Profile picture removed.");
        return "redirect:/profile/settings";
    }
}
