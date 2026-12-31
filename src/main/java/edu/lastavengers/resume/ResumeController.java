package edu.lastavengers.resume;

import java.security.Principal;

import jakarta.servlet.http.HttpSession;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
class ResumeController {
    private final boolean accountsEnabled;

    ResumeController(Environment environment) {
        accountsEnabled = environment.matchesProfiles("postgres");
    }

    @GetMapping("/login")
    String login(Principal user, HttpSession session, Model model) {
        if (user != null) {
            return "redirect:/builder";
        }
        model.addAttribute("accountsEnabled", accountsEnabled);
        model.addAttribute("registered", session.getAttribute("registered"));
        session.removeAttribute("registered");
        return "login";
    }

    enum Layout {
        CLASSIC("Academic Classic"),
        MODERN("Modern Minimal"),
        EDITORIAL("Editorial");

        private final String title;

        Layout(String title) {
            this.title = title;
        }

        public String getTitle() {
            return title;
        }
    }

    record Draft(String name, String college, String program, String specialization,
                 String role, String experience) {
        boolean complete() {
            return present(name) && present(college) && present(program) && present(role);
        }

        private static boolean present(String value) {
            return value != null && !value.isBlank();
        }
    }

    @GetMapping("/")
    String gallery(@RequestParam(defaultValue = "CLASSIC") Layout layout,
                   Principal user, Model model) {
        model.addAttribute("accountsEnabled", accountsEnabled);
        model.addAttribute("signedIn", user != null);
        model.addAttribute("layouts", Layout.values());
        model.addAttribute("layout", layout);
        return "gallery";
    }

    @GetMapping("/builder")
    String builder(@RequestParam(defaultValue = "CLASSIC") Layout layout, Model model) {
        return showBuilder(new Draft("", "", "", "", "", ""), layout, model);
    }

    private String showBuilder(Draft draft, Layout layout, Model model) {
        model.addAttribute("draft", draft);
        model.addAttribute("layout", layout);
        model.addAttribute("programs", ProgramCatalog.suggestions());
        return "builder";
    }

    @PostMapping("/preview")
    String preview(@ModelAttribute("draft") Draft draft,
                   @RequestParam(defaultValue = "CLASSIC") Layout layout, Model model) {
        if (!draft.complete()) {
            model.addAttribute("error", "Enter your name, college, program and target role.");
            return showBuilder(draft, layout, model);
        }
        model.addAttribute("layout", layout);
        return "preview";
    }
}
