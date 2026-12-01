package com.example.secretprovider.secret;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import javax.servlet.http.HttpServletResponse;
import java.util.Optional;

/**
 * Flow:
 * <ol>
 *   <li>GET /            - form to enter a secret</li>
 *   <li>POST /secrets    - stores it, redirects to /created (link passed as a flash attribute)</li>
 *   <li>GET /s/{id}      - confirmation page with a "Reveal" button (does NOT consume the secret,
 *                          so link previews in chat apps can't burn it)</li>
 *   <li>POST /s/{id}     - shows the secret once and deletes it</li>
 * </ol>
 */
@Controller
public class SecretController {

    private final SecretService secretService;

    public SecretController(SecretService secretService) {
        this.secretService = secretService;
    }

    @GetMapping("/")
    public String form(Model model) {
        addLimits(model);
        return "index";
    }

    @PostMapping("/secrets")
    public String create(@RequestParam(name = "secret", required = false) String secret,
                         Model model, RedirectAttributes redirect) {
        String id;
        try {
            id = secretService.store(secret);
        } catch (IllegalArgumentException e) {
            model.addAttribute("error", e.getMessage());
            model.addAttribute("secret", secret);
            addLimits(model);
            return "index";
        }
        String link = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/s/{id}").buildAndExpand(id).toUriString();
        redirect.addFlashAttribute("link", link);
        return "redirect:/created";
    }

    /** Shows the new link once (flash attribute); a refresh goes back to the form. */
    @GetMapping("/created")
    public String created(Model model) {
        if (!model.containsAttribute("link")) {
            return "redirect:/";
        }
        model.addAttribute("ttlDays", secretService.getTtl().toDays());
        return "created";
    }

    @GetMapping("/s/{id}")
    public String confirm(@PathVariable String id, Model model, HttpServletResponse response) {
        if (!secretService.exists(id)) {
            response.setStatus(HttpStatus.NOT_FOUND.value());
            return "gone";
        }
        model.addAttribute("id", id);
        return "confirm";
    }

    @PostMapping("/s/{id}")
    public String reveal(@PathVariable String id, Model model, HttpServletResponse response) {
        Optional<String> secret = secretService.reveal(id);
        if (secret.isEmpty()) {
            response.setStatus(HttpStatus.NOT_FOUND.value());
            return "gone";
        }
        model.addAttribute("secret", secret.get());
        return "secret";
    }

    private void addLimits(Model model) {
        model.addAttribute("maxLength", secretService.getMaxLength());
        model.addAttribute("ttlDays", secretService.getTtl().toDays());
    }
}
