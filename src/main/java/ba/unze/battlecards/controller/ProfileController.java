package ba.unze.battlecards.controller;

import ba.unze.battlecards.model.UserAccount;
import ba.unze.battlecards.service.ProfileAvatarService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.security.Principal;

@Controller
public class ProfileController {
    private final ProfileAvatarService avatars;

    public ProfileController(ProfileAvatarService avatars) {
        this.avatars = avatars;
    }

    @GetMapping("/profile")
    public String profile(Model model) {
        model.addAttribute("page", "profile");
        return "profile";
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
        return "redirect:/profile";
    }
}
