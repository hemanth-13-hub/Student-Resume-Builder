package edu.lastavengers.resume;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;

@Controller
class ResumeController {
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
    String gallery() {
        return "gallery";
    }

    @GetMapping("/builder")
    String builder(Model model) {
        model.addAttribute("draft", new Draft("", "", "", "", "", ""));
        return "builder";
    }

    @PostMapping("/preview")
    String preview(@ModelAttribute("draft") Draft draft, Model model) {
        if (!draft.complete()) {
            model.addAttribute("error", "Enter your name, college, program and target role.");
            return "builder";
        }
        return "preview";
    }
}
