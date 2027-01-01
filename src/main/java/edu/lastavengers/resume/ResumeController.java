package edu.lastavengers.resume;

import java.io.IOException;
import java.security.Principal;
import java.util.List;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.core.env.Environment;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
class ResumeController {
    private final boolean accountsEnabled;
    private final boolean mailEnabled;

    ResumeController(Environment environment) {
        accountsEnabled = environment.matchesProfiles("postgres");
        mailEnabled = accountsEnabled && environment.getProperty("resume.mail-enabled", Boolean.class, false);
    }

    @ModelAttribute("accountsEnabled")
    boolean accountsEnabled() {
        return accountsEnabled;
    }

    @GetMapping("/login")
    String login(Principal user, HttpSession session, Model model,
                 HttpServletRequest request, HttpServletResponse response) {
        if (user != null) {
            return "redirect:/";
        }
        // Keep only a valid template choice when Spring discards the original destination.
        var saved = new HttpSessionRequestCache().getRequest(request, response);
        session.removeAttribute("loginLayout");
        if (saved != null) {
            String[] choices = saved.getParameterValues("layout");
            if (choices != null && choices.length == 1) {
                for (Layout option : Layout.values()) {
                    if (option.name().equals(choices[0])) session.setAttribute("loginLayout", option);
                }
            }
        }
        model.addAttribute("mailEnabled", mailEnabled);
        model.addAttribute("registered", session.getAttribute("registered"));
        session.removeAttribute("registered");
        return "login";
    }

    enum Layout {
        CLASSIC("Academic Classic"),
        ENGINEERING("Engineering"),
        EDITORIAL("Editorial"),
        MODERN("Modern Minimal"),
        CLINICAL("Clinical"),
        BUSINESS("Business"),
        RESEARCH("Research"),
        PORTFOLIO("Portfolio");

        private final String title;

        Layout(String title) {
            this.title = title;
        }

        public String getTitle() {
            return title;
        }

        // One reading order for the live preview, full preview and both file formats.
        public List<String> getSections() {
            return switch (this) {
                case ENGINEERING -> List.of("Skills", "Projects", "Experience", "Education", "Certifications", "Achievements");
                case CLINICAL -> List.of("Education", "Certifications", "Experience", "Skills", "Projects", "Achievements");
                case BUSINESS -> List.of("Experience", "Achievements", "Projects", "Skills", "Education", "Certifications");
                case RESEARCH -> List.of("Education", "Projects", "Achievements", "Experience", "Skills", "Certifications");
                case PORTFOLIO -> List.of("Projects", "Skills", "Achievements", "Experience", "Education", "Certifications");
                default -> List.of("Education", "Skills", "Projects", "Experience", "Certifications", "Achievements");
            };
        }

        public boolean isProfessional() {
            return this == ENGINEERING || this == CLINICAL || this == BUSINESS || this == RESEARCH || this == PORTFOLIO;
        }
    }

    // Keep the private draft title and ID separate from the printable résumé.
    record DraftInfo(Long draftId, String draftTitle) {}

    @InitBinder({"draft", "info"})
    void bindDraft(WebDataBinder binder) {
        binder.setDeclarativeBinding(true);
    }

    @GetMapping("/")
    String gallery(@RequestParam(required = false) Layout layout,
                   Principal user, Model model, HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (user != null && session != null) {
            if (layout == null && session.getAttribute("loginLayout") instanceof Layout chosen) {
                layout = chosen;
            }
            session.removeAttribute("loginLayout");
        }
        model.addAttribute("signedIn", user != null);
        model.addAttribute("layouts", Layout.values());
        model.addAttribute("layout", layout == null ? Layout.CLASSIC : layout);
        return "gallery";
    }

    @GetMapping("/builder")
    String start(@ModelAttribute("draft") ResumeDraft draft,
                 @RequestParam(defaultValue = "CLASSIC") Layout layout, Model model) {
        // A new-template link must never select an existing draft for overwriting.
        return builder(draft, new DraftInfo(null, null), layout, model);
    }

    @PostMapping("/builder")
    String builder(@ModelAttribute("draft") ResumeDraft draft,
                   @ModelAttribute("info") DraftInfo info,
                   @RequestParam(defaultValue = "CLASSIC") Layout layout, Model model) {
        model.addAttribute("info", info);
        model.addAttribute("layout", layout);
        ProgramCatalog.addTo(model);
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
                   @ModelAttribute("info") DraftInfo info,
                   @RequestParam Map<String, String> fields,
                   @RequestParam(defaultValue = "CLASSIC") Layout layout, Model model) {
        if (!draft.complete()) {
            model.addAttribute("error", "Enter your name, college, program and target role.");
        } else if (errors.hasFieldErrors("email")) {
            model.addAttribute("error", "Enter a valid contact email address.");
        } else if (draft.present(draft.github()) && !draft.validGithub()) {
            model.addAttribute("error", "Enter a GitHub profile like https://github.com/username or leave it blank.");
        } else if (!draft.linksValid()) {
            model.addAttribute("error", "Use complete links starting with https:// or http://.");
        } else {
            model.addAttribute("layout", layout);
            // The edit form gets a fresh CSRF token from Spring Security.
            fields.remove("_csrf");
            model.addAttribute("fields", fields);
            return "preview";
        }
        return builder(draft, info, layout, model);
    }

    @PostMapping("/download/{format:pdf|template-pdf|docx}")
    String download(@PathVariable String format, @Valid @ModelAttribute("draft") ResumeDraft draft,
                    BindingResult errors, @ModelAttribute("info") DraftInfo info,
                    @RequestParam Map<String, String> fields,
                    @RequestParam(defaultValue = "CLASSIC") Layout layout,
                    Model model, HttpServletResponse response) throws IOException {
        // A download is a fresh request. Validate it just like the full preview.
        String view = preview(draft, errors, info, fields, layout, model);
        if (model.containsAttribute("error")) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            return view;
        }
        boolean pdf = !format.equals("docx");
        var resume = ResumeDocument.from(draft, layout);
        byte[] file;
        try {
            file = pdf ? PdfExport.render(resume, format.equals("pdf")) : WordExport.render(resume);
        } catch (PdfExport.UnsupportedText unsupported) {
            model.addAttribute("exportError", "The PDF font cannot display some characters. Download Word or use Print → Save as PDF in your browser.");
            return "preview";
        }
        response.setContentType(pdf ? "application/pdf"
            : "application/vnd.openxmlformats-officedocument.wordprocessingml.document");
        response.setHeader("Content-Disposition", "attachment; filename=\"resume." + format + "\"");
        response.setHeader("Cache-Control", "private, no-store");
        response.setContentLength(file.length);
        response.getOutputStream().write(file);
        return null;
    }
}
