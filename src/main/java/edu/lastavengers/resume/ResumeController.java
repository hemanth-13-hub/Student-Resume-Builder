package edu.lastavengers.resume;

import java.security.Principal;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
class ResumeController {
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
        model.addAttribute("signedIn", user != null);
        model.addAttribute("layouts", Layout.values());
        model.addAttribute("layout", layout);
        return "gallery";
    }

    @GetMapping("/builder")
    String builder(@RequestParam(defaultValue = "CLASSIC") Layout layout, Model model) {
        model.addAttribute("layout", layout);
        model.addAttribute("draft", new Draft("", "", "", "", "", ""));
        return "builder";
    }

    @PostMapping("/preview")
    String preview(@ModelAttribute("draft") Draft draft,
                   @RequestParam(defaultValue = "CLASSIC") Layout layout, Model model) {
        model.addAttribute("layout", layout);
        if (!draft.complete()) {
            model.addAttribute("error", "Enter your name, college, program and target role.");
            return "builder";
        }
        return "preview";
    }
}
