package edu.lastavengers.resume;

import java.nio.charset.StandardCharsets;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@Profile("postgres")
class StudentSettings {
    private final UserRepository users;
    private final JdbcTemplate jdbc;
    private final PasswordEncoder encoder;
    private final SessionRegistry sessions;
    private final TransactionTemplate transactions;
    private final boolean production;

    StudentSettings(UserRepository users, JdbcTemplate jdbc, PasswordEncoder encoder,
                    SessionRegistry sessions, TransactionTemplate transactions, Environment env) {
        this.users = users;
        this.jdbc = jdbc;
        this.encoder = encoder;
        this.sessions = sessions;
        this.transactions = transactions;
        this.production = env.matchesProfiles("production");
    }

    @PostMapping("/drafts/sign-out-others")
    String signOutOthers(Authentication student, HttpServletRequest request, RedirectAttributes redirect) {
        String current = request.getSession().getId();
        sessions.getAllSessions(student.getPrincipal(), false).stream()
                .filter(session -> !session.getSessionId().equals(current))
                .forEach(session -> session.expireNow());
        redirect.addFlashAttribute("settingsMessage", "Other sessions will sign out on their next request.");
        return "redirect:/drafts#settings";
    }

    @PostMapping("/drafts/password")
    String changePassword(Authentication student, @RequestParam String currentPassword,
                          @RequestParam String newPassword, @RequestParam String repeatPassword,
                          HttpServletRequest request, HttpServletResponse response, RedirectAttributes redirect) {
        var account = users.findByEmailIgnoreCase(student.getName()).orElseThrow();
        if (currentPassword.isBlank() || tooLong(currentPassword) || !account.matchesPassword(currentPassword, encoder)) {
            return error(redirect, "Check your current password.");
        }
        if (newPassword.isBlank() || tooLong(newPassword)) {
            return error(redirect, "Enter a nonblank password up to 72 UTF-8 bytes.");
        }
        if (production && ProductionSettings.tooShort(newPassword)) {
            return error(redirect, "Choose at least 15 characters.");
        }
        if (!newPassword.equals(repeatPassword)) return error(redirect, "The new passwords do not match.");
        if (newPassword.equals(currentPassword)) return error(redirect, "Choose a different password.");

        // Check the previous hash when writing so a concurrent reset wins.
        // Changing a password cannot mark an unverified email as verified.
        String replacement = encoder.encode(newPassword);
        boolean changed = Boolean.TRUE.equals(transactions.execute(status -> {
            int count = jdbc.update("UPDATE users SET password_hash=? WHERE id=? AND password_hash=?",
                    replacement, account.getId(), account.passwordHash());
            if (count != 1) return false;
            jdbc.update("DELETE FROM account_codes WHERE user_id=?", account.getId());
            return true;
        }));
        if (!changed) return error(redirect, "The account changed. Sign in again before retrying.");
        sessions.getAllSessions(student.getPrincipal(), false).forEach(session -> session.expireNow());
        new SecurityContextLogoutHandler().logout(request, response, student);
        redirect.addFlashAttribute("passwordChanged", true);
        return "redirect:/login";
    }

    private static boolean tooLong(String password) {
        return password.getBytes(StandardCharsets.UTF_8).length > 72;
    }

    private static String error(RedirectAttributes redirect, String message) {
        redirect.addFlashAttribute("settingsError", message);
        return "redirect:/drafts#settings";
    }
}
