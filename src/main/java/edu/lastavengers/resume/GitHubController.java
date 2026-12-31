package edu.lastavengers.resume;

import java.security.Principal;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Optional;

import jakarta.servlet.http.HttpSession;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@Profile("postgres")
@RequestMapping("/github")
class GitHubController {
    private static final String PENDING = "githubPending";
    private static final SecureRandom RANDOM = new SecureRandom();
    private final GitHubClient github;
    private final UserRepository users;
    private final JdbcTemplate jdbc;

    GitHubController(GitHubClient github, UserRepository users, JdbcTemplate jdbc) {
        this.github = github;
        this.users = users;
        this.jdbc = jdbc;
    }

    private record Pending(long owner, String state, String verifier, Instant expires) {}
    record Selection(boolean configured, String login, List<GitHubClient.Project> projects, boolean more) {}

    private long ownerId(Principal student) {
        return users.findByEmailIgnoreCase(student.getName())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN)).getId();
    }

    private static String randomValue() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private Optional<GitHubClient.Account> linked(long owner) {
        return jdbc.query("SELECT github_id, login FROM github_links WHERE owner_id = ?",
            (row, index) -> new GitHubClient.Account(row.getLong(1), row.getString(2)), owner)
            .stream().findFirst();
    }

    @PostMapping("/connect")
    ResponseEntity<Void> connect(Principal student, HttpSession session) {
        if (!github.configured()) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
        long owner = ownerId(student);
        if (linked(owner).isPresent()) throw new ResponseStatusException(HttpStatus.CONFLICT);
        var pending = new Pending(owner, randomValue(), randomValue(), Instant.now().plusSeconds(600));
        session.setAttribute(PENDING, pending);
        return ResponseEntity.status(HttpStatus.SEE_OTHER)
            .location(github.authorize(pending.state(), pending.verifier())).build();
    }

    @GetMapping("/callback")
    String callback(@RequestParam(defaultValue = "") String state, @RequestParam(defaultValue = "") String code,
                    Principal student, HttpSession session, RedirectAttributes redirect) {
        Pending pending;
        synchronized (session) {
            pending = (Pending) session.getAttribute(PENDING);
            if (pending == null || !pending.state().equals(state)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
            }
            session.removeAttribute(PENDING);
        }
        if (pending.owner() != ownerId(student) || Instant.now().isAfter(pending.expires())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        if (!code.isBlank()) {
            try {
                var account = github.verify(code, pending.verifier());
                int inserted = jdbc.update("""
                    INSERT INTO github_links (owner_id, github_id, login) VALUES (?, ?, ?)
                    ON CONFLICT (owner_id) DO NOTHING
                    """, pending.owner(), account.id(), account.login());
                if (inserted == 1) redirect.addFlashAttribute("linkedLogin", account.login());
            } catch (RestClientException unavailable) {
                // Never copy a GitHub response or a token into the browser or logs.
            }
        }
        return "redirect:/github/result";
    }

    @GetMapping("/result")
    String result() {
        return "github-result";
    }

    @GetMapping("/projects")
    @ResponseBody
    Selection projects(@RequestParam(defaultValue = "1") int page, Principal student) {
        if (page < 1) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        var account = linked(ownerId(student));
        if (account.isEmpty()) return new Selection(github.configured(), null, List.of(), false);
        try {
            var result = github.projects(account.get(), page);
            return new Selection(github.configured(), account.get().login(), result.projects(), result.more());
        } catch (RestClientException unavailable) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY);
        }
    }

    @PostMapping("/disconnect")
    ResponseEntity<Void> disconnect(Principal student, HttpSession session) {
        session.removeAttribute(PENDING);
        jdbc.update("DELETE FROM github_links WHERE owner_id = ?", ownerId(student));
        return ResponseEntity.noContent().build();
    }
}
