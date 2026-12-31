package edu.lastavengers.resume;

import java.security.Principal;
import java.util.regex.Pattern;

import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@Profile("postgres")
class GalleryController {
    private static final int PAGE_SIZE = 10;
    private static final Pattern CONTACT = Pattern.compile(
        "(?i)@|https?://|www[.]|(?:linkedin|github)[.]com/|(?:[0-9][ ().+-]{0,3}){10}");
    private final JdbcTemplate jdbc;

    GalleryController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    record Submission(long id, String copy, boolean contactRisk) {}

    // Recheck membership on each request, including after an administrator loses access.
    private Long reviewer(Principal viewer) {
        if (viewer == null) return null;
        return jdbc.query("""
            SELECT u.id FROM users u JOIN gallery_reviewers r ON r.user_id = u.id
            WHERE upper(u.email) = upper(?)
            """, (row, index) -> row.getLong(1), viewer.getName()).stream().findFirst().orElse(null);
    }

    private long requireReviewer(Principal viewer) {
        Long id = reviewer(viewer);
        if (id == null) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        return id;
    }

    @GetMapping("/gallery")
    String gallery(@RequestParam(defaultValue = "0") int page, Principal viewer, Model model) {
        var copies = jdbc.queryForList("""
            SELECT p.approved_copy FROM gallery_permissions p
            JOIN gallery_reviews r ON r.permission_id = p.id
            WHERE r.published ORDER BY r.reviewed_at DESC, p.id DESC LIMIT ? OFFSET ?
            """, String.class, PAGE_SIZE + 1, Math.max(0L, page) * PAGE_SIZE);
        model.addAttribute("copies", copies.stream().limit(PAGE_SIZE).toList());
        model.addAttribute("more", copies.size() > PAGE_SIZE);
        model.addAttribute("page", Math.max(0, page));
        model.addAttribute("reviewer", reviewer(viewer) != null);
        model.addAttribute("signedIn", viewer != null);
        return "examples";
    }

    @GetMapping("/admin/gallery")
    String queue(Principal viewer, Model model) {
        long reviewerId = requireReviewer(viewer);
        model.addAttribute("accountsEnabled", true);
        model.addAttribute("submissions", jdbc.query("""
            SELECT p.id, p.approved_copy FROM gallery_permissions p
            LEFT JOIN gallery_reviews r ON r.permission_id = p.id
            WHERE r.permission_id IS NULL AND p.owner_id <> ? ORDER BY p.id LIMIT ?
            """, (row, index) -> {
                String copy = row.getString(2);
                return new Submission(row.getLong(1), copy, CONTACT.matcher(copy).find());
            }, reviewerId, PAGE_SIZE));
        return "gallery-review";
    }

    @PostMapping("/admin/gallery/{id}/{decision:publish|decline}")
    @Transactional
    String decide(@PathVariable long id, @PathVariable String decision, Principal viewer,
                  @RequestParam(defaultValue = "false") boolean checked, RedirectAttributes redirect) {
        long reviewerId = requireReviewer(viewer);
        boolean publish = decision.equals("publish");
        if (publish && !checked) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        // Use the stored consent record only. Never accept replacement text from a reviewer.
        String copy = jdbc.query("""
            SELECT approved_copy FROM gallery_permissions WHERE id = ? AND owner_id <> ? FOR UPDATE
            """, (row, index) -> row.getString(1), id, reviewerId).stream().findFirst()
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (publish && CONTACT.matcher(copy).find()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        int count = jdbc.update("""
            INSERT INTO gallery_reviews (permission_id, reviewer_id, published)
            SELECT p.id, r.user_id, ? FROM gallery_permissions p
            JOIN gallery_reviewers r ON r.user_id = ? AND p.owner_id <> r.user_id
            WHERE p.id = ? AND p.approved_copy = ?
            ON CONFLICT (permission_id) DO NOTHING
            """, publish, reviewerId, id, copy);
        if (count != 1) throw new ResponseStatusException(HttpStatus.CONFLICT);
        redirect.addFlashAttribute("notice", publish ? "Published the approved copy." : "Declined the copy. It stays private.");
        return "redirect:/admin/gallery";
    }
}
