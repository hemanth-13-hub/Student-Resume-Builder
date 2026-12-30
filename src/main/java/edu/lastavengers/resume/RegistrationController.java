package edu.lastavengers.resume;

import java.nio.charset.StandardCharsets;

import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@Profile("postgres")
class RegistrationController {
    private final UserRepository users;
    private final PasswordEncoder encoder;

    RegistrationController(UserRepository users, PasswordEncoder encoder) {
        this.users = users;
        this.encoder = encoder;
    }

    record Registration(
        @NotBlank @Size(max = 254) @Email(regexp = ".+@.+\\..+") String email,
        @NotBlank String password
    ) {
        Registration {
            email = email == null ? "" : email.strip();
        }
    }

    @GetMapping("/register")
    String register(@RequestParam(required = false) ResumeController.Layout layout, Model model) {
        model.addAttribute("layout", layout);
        return "register";
    }

    @PostMapping("/register")
    String create(@Valid @ModelAttribute Registration form, BindingResult errors,
                  @RequestParam(required = false) ResumeController.Layout layout,
                  HttpSession session, Model model, RedirectAttributes redirect) {
        model.addAttribute("layout", layout);
        model.addAttribute("email", form.email());
        if (errors.hasFieldErrors("email")) {
            model.addAttribute("error", "Enter a valid email address.");
            return "register";
        }
        String password = form.password();
        if (errors.hasFieldErrors("password") || password.codePointCount(0, password.length()) < 15
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            model.addAttribute("error", "Use at least 15 characters and at most 72 UTF-8 bytes.");
            return "register";
        }

        UserAccount account = new UserAccount(form.email(), password, encoder);
        if (users.findByEmailIgnoreCase(account.getEmail()).isPresent()) {
            return duplicateEmail(model);
        }

        // Two requests can pass the lookup before either saves the account.
        try {
            users.saveAndFlush(account);
        } catch (DataIntegrityViolationException duplicate) {
            if (users.findByEmailIgnoreCase(form.email()).isEmpty()) {
                throw duplicate;
            }
            return duplicateEmail(model);
        }

        session.setAttribute("registered", true);
        // A visitor arriving from /login already has a saved builder request.
        if (layout == null) {
            return "redirect:/login";
        }
        redirect.addAttribute("layout", layout);
        return "redirect:/builder";
    }

    private String duplicateEmail(Model model) {
        model.addAttribute("error", "Try logging in or use a different email address.");
        return "register";
    }
}
