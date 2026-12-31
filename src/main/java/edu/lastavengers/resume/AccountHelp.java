package edu.lastavengers.resume;

import java.nio.charset.StandardCharsets;
import jakarta.servlet.http.HttpSession;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@Profile("postgres")
@ConditionalOnProperty(name = "resume.mail-enabled", havingValue = "true")
@RequestMapping("/account")
class AccountHelp {
    private final AccountCodes codes;

    private final boolean production;

    AccountHelp(AccountCodes codes, org.springframework.core.env.Environment env) {
        this.codes = codes;
        production = env.matchesProfiles("production");
    }

    @GetMapping("/recover")
    String recover() { return "account-help"; }

    @PostMapping("/recover")
    String request(@RequestParam String email) {
        if (!email.isBlank() && email.length() <= 254) codes.begin(email.strip(), false);
        return "redirect:/account/confirm";
    }

    @GetMapping("/confirm")
    String form(Model model) {
        model.addAttribute("confirm", true);
        model.addAttribute("production", production);
        return "account-help";
    }

    @PostMapping("/confirm")
    String confirm(@RequestParam String code, @RequestParam String password, Model model,
                   HttpSession session, RedirectAttributes redirect) {
        if (production && ProductionSettings.tooShort(password)) {
            model.addAttribute("error", "Use at least 15 characters for your password.");
            return form(model);
        }
        if (password.isBlank() || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            model.addAttribute("error", "Enter a nonblank password of up to 72 UTF-8 bytes.");
            return form(model);
        }
        if (!codes.confirm(code.strip(), password)) {
            model.addAttribute("error", "Invalid or expired code. Use the latest code or request another.");
            return form(model);
        }
        session.setAttribute("registered", true);
        var layout = session.getAttribute("registrationLayout");
        session.removeAttribute("registrationLayout");
        if (layout == null) return "redirect:/login";
        redirect.addAttribute("layout", layout);
        return "redirect:/builder";
    }
}
