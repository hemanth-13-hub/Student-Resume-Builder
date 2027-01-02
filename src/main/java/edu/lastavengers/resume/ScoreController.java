package edu.lastavengers.resume;

import java.io.IOException;
import java.security.Principal;
import java.util.UUID;

import jakarta.servlet.http.HttpServletResponse;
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
import org.springframework.web.multipart.MultipartFile;

@Controller
@Profile("postgres")
class ScoreController {
    record Permission(long id, String copy, String status) {}
    private final JdbcTemplate jdbc;
    private final UserRepository users;
    @org.springframework.beans.factory.annotation.Value("${resume.browser-reader:false}")
    private boolean browserReader;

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
        model.addAttribute("browserReader", browserReader);
        return "score";
    }

    @PostMapping("/score")
    String score(@RequestParam(defaultValue = "") String resume, @RequestParam String role,
                 @RequestParam(required = false) MultipartFile file,
                 @RequestParam(defaultValue = "") String hardSkills, @RequestParam(defaultValue = "") String softSkills,
                 @RequestParam(defaultValue = "false") boolean experienced,
                 @RequestParam(defaultValue = "false") boolean review,
                 @RequestParam(defaultValue = "") String job,
                 @RequestParam(defaultValue = "false") boolean saveScore,
                 Principal student, HttpSession session, Model model) {
        java.util.List<ResumeChecklist.Check> checks;
        try {
            if (job.length() > 15000) throw new IllegalArgumentException("Use up to 15,000 characters for the job description.");
            if (role.isBlank() || role.length() > 150 || hardSkills.length() > 2000 || softSkills.length() > 2000) {
                throw new IllegalArgumentException("Enter a target role up to 150 characters and keep each skill list under 2,000 characters.");
            }
            boolean uploaded = file != null && (!file.isEmpty() || !java.util.Objects.toString(file.getOriginalFilename(), "").isBlank());
            if (browserReader && uploaded) {
                throw new IllegalArgumentException("Read the file in your browser or paste its text.");
            }
            if (uploaded == !resume.isBlank()) {
                throw new IllegalArgumentException("Choose one file or paste your résumé text.");
            }
            var document = uploaded ? DocumentReader.read(file) : null;
            if (document != null) resume = document.text();
            if (resume.length() > 20000) throw new IllegalArgumentException("Use up to 20,000 characters of résumé text.");
            checks = AtsRubric.assess(resume, role, hardSkills, softSkills, experienced, document);
            model.addAttribute("wordFile", uploaded && document.pages() == 0);
            model.addAttribute("pdfFile", uploaded && document.pages() > 0);
            model.addAttribute("jobTerms", !hardSkills.isBlank() || !softSkills.isBlank());
        } catch (IllegalArgumentException invalid) {
            model.addAttribute("error", invalid.getMessage());
            return form(model);
        }
        long passed = checks.stream().filter(ResumeChecklist.Check::passed).count();
        long score = passed * 100 / checks.size();
        var comparison = job.isBlank() ? null : JobMatch.compare(job, resume);
        if (saveScore) {
            jdbc.update("INSERT INTO score_history(owner_id,target_role,score,job_match) VALUES (?,?,?,?)",
                owner(student), role.strip(), (int)score, comparison == null ? null : comparison.percent());
            model.addAttribute("savedScore", true);
        }
        model.addAttribute("comparison", comparison);
        model.addAttribute("months", JobMatch.months(resume, java.time.YearMonth.now()));
        model.addAttribute("projectIdea", JobMatch.project(role));
        model.addAttribute("roleTip", RoleGuide.forTitle(ResumeChecklist.words(role)).suggestion());
        model.addAttribute("passed", passed);
        model.addAttribute("score", score);
        model.addAttribute("checks", checks);
        model.addAttribute("role", role);
        if (review) prepareReview(resume, model);
        String ticket = UUID.randomUUID().toString();
        session.setAttribute("scoreTicket", ticket);
        model.addAttribute("ticket", ticket);
        return form(model);
    }

    private void prepareReview(String text, Model model) {
        model.addAttribute("reviewText", text);
        model.addAttribute("edits", ResumeReview.suggestions(text));
    }

    @PostMapping("/score/review/{format:pdf|docx}")
    String exportReview(@PathVariable String format, @RequestParam String revised,
                        @RequestParam(defaultValue = "false") boolean confirmed,
                        Model model, HttpServletResponse response) throws IOException {
        String text = revised.replace("\r\n", "\n").replace('\r', '\n');
        if (!confirmed || text.isBlank() || text.length() > 20000 || text.lines().limit(501).count() > 500
                || text.chars().anyMatch(c -> c < 32 && c != '\n' && c != '\t')) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        var document = ResumeReview.document(text);
        boolean pdf = format.equals("pdf");
        byte[] bytes;
        try {
            bytes = pdf ? PdfExport.render(document, true) : WordExport.render(document);
        } catch (PdfExport.UnsupportedText error) {
            prepareReview(text, model);
            model.addAttribute("reviewError", "This PDF font cannot display some characters. Download Word to keep your text.");
            return form(model);
        }
        response.setContentType(pdf ? "application/pdf"
            : "application/vnd.openxmlformats-officedocument.wordprocessingml.document");
        response.setHeader("Content-Disposition", "attachment; filename=\"Reviewed_Resume." + format + "\"");
        response.setHeader("Cache-Control", "private, no-store");
        response.getOutputStream().write(bytes);
        return null;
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
            """
            SELECT p.id, p.approved_copy,
                   CASE WHEN r.published THEN 'Published' WHEN NOT r.published THEN 'Declined'
                        ELSE 'Pending review' END
            FROM gallery_permissions p LEFT JOIN gallery_reviews r ON r.permission_id = p.id
            WHERE p.owner_id = ? ORDER BY p.id DESC
            """, (row, index) -> new Permission(row.getLong(1), row.getString(2), row.getString(3)), owner(student)));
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
