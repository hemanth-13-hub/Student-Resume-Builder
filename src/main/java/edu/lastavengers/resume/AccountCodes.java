package edu.lastavengers.resume;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile("postgres")
@ConditionalOnProperty(name = "resume.mail-enabled", havingValue = "true")
class AccountCodes {
    private final SecureRandom random = new SecureRandom();
    private final JdbcTemplate jdbc;
    private final PasswordEncoder encoder;
    private final JavaMailSender mail;
    private final String sender;
    private final SessionRegistry sessions;
    private final UserRepository users;

    AccountCodes(JdbcTemplate jdbc, PasswordEncoder encoder, JavaMailSender mail,
                 @Value("${resume.mail-from}") String sender, SessionRegistry sessions, UserRepository users) {
        this.users = users;
        this.jdbc = jdbc;
        this.encoder = encoder;
        this.mail = mail;
        this.sender = sender;
        this.sessions = sessions;
    }

    void begin(String email, boolean registration) {
        if (registration) {
            // Only someone with the email code can choose the first usable password.
            jdbc.update("INSERT INTO users(email, password_hash) VALUES (?, ?) ON CONFLICT DO NOTHING",
                email, encoder.encode(UUID.randomUUID().toString()));
        }
        String code = HexFormat.of().formatHex(random.generateSeed(16));
        byte[] digest = digest(code);
        var recipients = jdbc.queryForList("""
            INSERT INTO account_codes(user_id, digest)
            SELECT id, ? FROM users WHERE upper(email) = upper(?) AND (NOT ? OR NOT email_verified)
            ON CONFLICT (user_id) DO UPDATE SET digest = excluded.digest, issued_at = CURRENT_TIMESTAMP
              WHERE account_codes.issued_at < CURRENT_TIMESTAMP - interval '1 minute'
            RETURNING (SELECT email FROM users WHERE id = account_codes.user_id)
            """, String.class, digest, email, registration);
        if (recipients.isEmpty()) return;
        var message = new SimpleMailMessage();
        message.setFrom(sender);
        message.setTo(recipients.getFirst());
        message.setSubject("Student Résumé Builder · Account confirmation");
        message.setText("Enter this code on the account confirmation page to verify your email and set your password. "
            + "It expires in 15 minutes. Do not share it. If you did not request this, ignore this email.\n\n" + code);
        try {
            mail.send(message);
        } catch (MailException failed) {
            jdbc.update("DELETE FROM account_codes WHERE digest = ?", digest);
            org.slf4j.LoggerFactory.getLogger(AccountCodes.class).warn("Account mail delivery failed.");
        }
    }

    @Transactional
    boolean confirm(String code, String password) {
        if (!code.matches("[0-9a-f]{32}")) return false;
        var ids = jdbc.queryForList("""
            DELETE FROM account_codes WHERE digest = ? AND issued_at > CURRENT_TIMESTAMP - interval '15 minutes'
            RETURNING user_id
            """, Long.class, digest(code));
        if (ids.isEmpty()) return false;
        UserAccount account = users.findById(ids.getFirst()).orElseThrow();
        account.verifyAndSetPassword(password, encoder);
        users.saveAndFlush(account);
        String email = account.getEmail();
        for (Object principal : sessions.getAllPrincipals()) {
            if (principal instanceof UserDetails user && user.getUsername().equalsIgnoreCase(email)) {
                sessions.getAllSessions(user, false).forEach(session -> session.expireNow());
            }
        }
        return true;
    }

    private static byte[] digest(String code) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(code.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException unavailable) {
            throw new IllegalStateException(unavailable);
        }
    }
}
