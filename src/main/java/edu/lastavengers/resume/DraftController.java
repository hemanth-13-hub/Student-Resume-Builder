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

    DraftController(DraftRepository drafts, UserRepository users) {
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
        model.addAttribute("drafts", drafts.list(ownerId(student)));
        return "drafts";
    }

    @GetMapping("/{id}")
    String open(@PathVariable long id, Principal student, Model model) {
        var saved = drafts.find(ownerId(student), id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        model.addAttribute("accountsEnabled", true);
        model.addAttribute("info", new DraftInfo(id, saved.title()));
        model.addAttribute("draft", saved.content());
        model.addAttribute("layout", saved.layout());
        model.addAttribute("programs", ProgramCatalog.suggestions());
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
