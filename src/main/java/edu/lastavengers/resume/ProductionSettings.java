package edu.lastavengers.resume;

import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@Profile("production")
final class ProductionSettings {
    ProductionSettings(Environment env) {
        if (!env.matchesProfiles("postgres & delivery") ||
                !env.getProperty("resume.mail-enabled", Boolean.class, false) ||
                !env.getProperty("server.servlet.session.cookie.secure", Boolean.class, false)) {
            throw new IllegalStateException("Production requires PostgreSQL, mail verification and secure cookies.");
        }
        for (String key : new String[]{"spring.datasource.password", "spring.mail.host", "spring.mail.username",
                "spring.mail.password", "resume.mail-from", "github.client-id", "github.client-secret"}) {
            if (env.getProperty(key, "").isBlank()) throw new IllegalStateException("Missing production setting " + key);
        }
        String host = env.getProperty("RESUME_DOMAIN", "");
        if (!host.matches("(?i)[a-z0-9-]+(?:[.][a-z0-9-]+)*") ||
                !("https://" + host + "/github/callback").equals(env.getProperty("github.callback-url"))) {
            throw new IllegalStateException("Configure the HTTPS callback on the production domain.");
        }
        if (!"/ipc/reader.sock".equals(System.getenv("RESUME_READER_SOCKET"))) {
            throw new IllegalStateException("Production requires the isolated reader socket.");
        }
    }

    static boolean tooShort(String password) {
        return password.codePointCount(0, password.length()) < 15;
    }

    // Existing demo passwords must not become valid on a public site after restoring a database.
    static PasswordEncoder protect(PasswordEncoder encoder) {
        return new PasswordEncoder() {
            @Override public String encode(CharSequence raw) {
                if (tooShort(raw.toString())) throw new IllegalArgumentException("Choose a longer password.");
                return encoder.encode(raw);
            }
            @Override public boolean matches(CharSequence raw, String hash) {
                return raw != null && !tooShort(raw.toString()) && encoder.matches(raw, hash);
            }
        };
    }
}
