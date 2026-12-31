package edu.lastavengers.resume;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import java.security.Principal;

import jakarta.servlet.http.HttpSession;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@Profile("postgres")
class ScoreController {
    record Check(String label, boolean passed, String suggestion) {}
    record Permission(long id, String copy) {}
    private final JdbcTemplate jdbc;
    private final UserRepository users;

    ScoreController(JdbcTemplate jdbc, UserRepository users) {
        this.jdbc = jdbc;
        this.users = users;
    }

    private long owner(Principal student) {
        return users.findByEmailIgnoreCase(student.getName())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN)).getId();
    }

    @GetMapping("/score")
    String form(Model model) {
        model.addAttribute("accountsEnabled", true);
        return "score";
    }

    @PostMapping("/score")
    String score(@RequestParam String resume, @RequestParam String role,
                 HttpSession session, Model model) {
        if (resume.isBlank() || role.isBlank() || resume.length() > 20000 || role.length() > 150) {
            model.addAttribute("error", "Enter a target role (up to 150 characters) and résumé text (up to 20,000 characters).");
            return form(model);
        }
        String text = resume.toLowerCase(Locale.ROOT);
        List<Check> checks = new ArrayList<>();
        checks.add(new Check("Contact email", contains(text, "\\S{1,64}@\\S{1,255}\\.\\S+"), "Include a professional email address."));
        checks.add(new Check("Education", contains(text, "\\b(education|degree|university|college|qualification)\\b"),
            "Add an Education section with your program and institution."));
        checks.add(new Check("Skills", contains(text, "\\b(skills?|competencies|tools|technologies)\\b"),
            "List skills you can demonstrate for this role."));
        checks.add(new Check("Practical experience", contains(text, "\\b(projects?|experience|internships?|rotations?|placements?|research)\\b"),
            "Describe a project, placement or internship and your contribution."));
        var ignored = Set.of("intern", "internship", "junior", "senior", "trainee", "and", "the", "for");
        var keywords = Pattern.compile("[\\p{L}\\p{N}]+").matcher(role.toLowerCase(Locale.ROOT)).results()
            .map(match -> match.group()).filter(word -> !ignored.contains(word)).distinct().toList();
        // Exclude the role heading itself when looking for evidence elsewhere.
        String body = text.replace(role.strip().toLowerCase(Locale.ROOT), " ");
        if (!keywords.isEmpty()) {
            checks.add(new Check("Role keywords", keywords.stream().anyMatch(word ->
                contains(body, "\\b" + Pattern.quote(word) + "\\b")),
                "Where accurate, describe your work using terms such as " + String.join(", ", keywords) + "."));
        }
        model.addAttribute("score", checks.stream().filter(Check::passed).count() * 100 / checks.size());
        model.addAttribute("checks", checks);
        model.addAttribute("role", role);
        String ticket = UUID.randomUUID().toString();
        session.setAttribute("scoreTicket", ticket);
        model.addAttribute("ticket", ticket);
        return form(model);
    }

    private boolean contains(String text, String regex) {
        return Pattern.compile(regex).matcher(text).find();
    }

    @PostMapping("/score/permission")
    String grant(@RequestParam String ticket, @RequestParam String copy,
                 @RequestParam(defaultValue = "false") boolean approve, Principal student,
                 HttpSession session, RedirectAttributes redirect) {
        if (!approve || copy.isBlank() || copy.length() > 20000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        synchronized (session) {
            if (!ticket.equals(session.getAttribute("scoreTicket"))) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Check the score again before sharing.");
            }
            jdbc.update("INSERT INTO gallery_permissions (owner_id, approved_copy) VALUES (?, ?)",
                owner(student), copy);
            session.removeAttribute("scoreTicket");
        }
        redirect.addFlashAttribute("notice", "Permission recorded. Your copy is pending review and is not public.");
        return "redirect:/permissions";
    }

    @GetMapping("/permissions")
    String permissions(Principal student, Model model) {
        model.addAttribute("accountsEnabled", true);
        model.addAttribute("permissions", jdbc.query(
            "SELECT id, approved_copy FROM gallery_permissions WHERE owner_id = ? ORDER BY id DESC",
            (row, index) -> new Permission(row.getLong(1), row.getString(2)), owner(student)));
        return "permissions";
    }

    @PostMapping("/permissions/{id}/withdraw")
    String withdraw(@PathVariable long id, Principal student, RedirectAttributes redirect) {
        if (jdbc.update("DELETE FROM gallery_permissions WHERE owner_id = ? AND id = ?", owner(student), id) != 1) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        redirect.addFlashAttribute("notice", "Permission withdrawn and the review copy deleted.");
        return "redirect:/permissions";
    }
}
