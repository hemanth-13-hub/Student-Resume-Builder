package edu.lastavengers.resume;

import java.security.Principal;

import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import edu.lastavengers.resume.ResumeController.DraftInfo;
import edu.lastavengers.resume.ResumeController.Layout;

@Controller
@Profile("postgres")
@RequestMapping("/drafts")
class DraftController {
    private final DraftRepository drafts;
    private final UserRepository users;

    private final org.springframework.jdbc.core.JdbcTemplate jdbc;
    record PastScore(long id, String role, int score, Integer jobMatch, java.time.Instant checkedAt) {}

    DraftController(DraftRepository drafts, UserRepository users, org.springframework.jdbc.core.JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        this.drafts = drafts;
        this.users = users;
    }

    @InitBinder({"draft", "info"})
    void bindDraft(WebDataBinder binder) {
        binder.setDeclarativeBinding(true);
    }

    // The signed-in account determines ownership, even if the résumé lists another email.
    private long ownerId(Principal student) {
        return users.findByEmailIgnoreCase(student.getName())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN)).getId();
    }

    @GetMapping
    String list(Principal student, Model model) {
        model.addAttribute("accountsEnabled", true);
        var account = users.findByEmailIgnoreCase(student.getName())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
        long owner = account.getId();
        model.addAttribute("email", account.getEmail());
        model.addAttribute("verified", account.verified());
        model.addAttribute("githubLogin", jdbc.queryForList(
            "SELECT login FROM github_links WHERE owner_id=?", String.class, owner).stream().findFirst().orElse(null));
        model.addAttribute("drafts", drafts.list(owner));
        model.addAttribute("history", jdbc.query("""
                SELECT id,target_role,score,job_match,checked_at FROM score_history
                WHERE owner_id=? ORDER BY id DESC LIMIT 20
                """, (r,i) -> new PastScore(r.getLong(1), r.getString(2), r.getInt(3),
                    r.getObject(4,Integer.class), r.getTimestamp(5).toInstant()), owner));
        return "drafts";
    }

    @PostMapping("/{id}/copy")
    String copy(@PathVariable long id, Principal student, RedirectAttributes redirect) {
        long copy = drafts.copy(ownerId(student), id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        redirect.addFlashAttribute("copied", true);
        return "redirect:/drafts/" + copy;
    }

    @PostMapping("/scores/{id}/delete")
    String deleteScore(@PathVariable long id, Principal student) {
        jdbc.update("DELETE FROM score_history WHERE owner_id=? AND id=?", ownerId(student), id);
        return "redirect:/drafts";
    }

    @PostMapping("/scores/clear")
    String clearScores(Principal student) {
        jdbc.update("DELETE FROM score_history WHERE owner_id=?", ownerId(student));
        return "redirect:/drafts";
    }

    @GetMapping("/{id}")
    String open(@PathVariable long id, Principal student, Model model) {
        var saved = drafts.find(ownerId(student), id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        model.addAttribute("accountsEnabled", true);
        model.addAttribute("info", new DraftInfo(id, saved.title()));
        model.addAttribute("draft", saved.content());
        model.addAttribute("layout", saved.layout());
        ProgramCatalog.addTo(model);
        return "builder";
    }

    @PostMapping
    String save(@ModelAttribute("draft") ResumeDraft draft, @ModelAttribute("info") DraftInfo info,
                @RequestParam Layout layout, Principal student, RedirectAttributes redirect) {
        long owner = ownerId(student);
        String title = info.draftTitle();
        if (title == null || title.isBlank()) {
            title = draft.present(draft.role()) ? draft.role() : "Untitled résumé";
        }
        title = title.strip();
        if (title.codePointCount(0, title.length()) > 100) {
            title = title.substring(0, title.offsetByCodePoints(0, 100));
        }
        Long id = info.draftId();
        if (id == null) {
            id = drafts.create(owner, title, layout, draft);
        } else if (!drafts.update(owner, id, title, layout, draft)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        redirect.addFlashAttribute("saved", true);
        return "redirect:/drafts/" + id;
    }

    @PostMapping("/{id}/delete")
    String delete(@PathVariable long id, Principal student, RedirectAttributes redirect) {
        if (!drafts.delete(ownerId(student), id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        redirect.addFlashAttribute("deleted", true);
        return "redirect:/drafts";
    }
}
