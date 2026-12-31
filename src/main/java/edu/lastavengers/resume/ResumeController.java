package edu.lastavengers.resume;

import java.security.Principal;
import java.util.Map;

import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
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

    @InitBinder("draft")
    void bindDraft(WebDataBinder binder) {
        binder.setDeclarativeBinding(true);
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

    @RequestMapping(path = "/builder", method = {RequestMethod.GET, RequestMethod.POST})
    String builder(@ModelAttribute("draft") ResumeDraft draft,
                   @RequestParam(defaultValue = "CLASSIC") Layout layout, Model model) {
        model.addAttribute("layout", layout);
        model.addAttribute("programs", ProgramCatalog.suggestions());
        return "builder";
    }

    @PostMapping("/preview/live")
    String livePreview(@ModelAttribute("draft") ResumeDraft draft,
                       @RequestParam(defaultValue = "CLASSIC") Layout layout, Model model) {
        model.addAttribute("layout", layout);
        return "preview :: sheet";
    }

    @PostMapping("/preview")
    String preview(@Valid @ModelAttribute("draft") ResumeDraft draft, BindingResult errors,
                   @RequestParam Map<String, String> fields,
                   @RequestParam(defaultValue = "CLASSIC") Layout layout, Model model) {
        if (!draft.complete()) {
            model.addAttribute("error", "Enter your name, college, program and target role.");
        } else if (errors.hasFieldErrors("email")) {
            model.addAttribute("error", "Enter a valid contact email address.");
        } else if (!draft.linksValid()) {
            model.addAttribute("error", "Use complete links starting with https:// or http://.");
        } else {
            model.addAttribute("layout", layout);
            // The edit form gets a fresh CSRF token from Spring Security.
            fields.remove("_csrf");
            model.addAttribute("fields", fields);
            return "preview";
        }
        return builder(draft, layout, model);
    }
}
