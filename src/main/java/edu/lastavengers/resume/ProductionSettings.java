package edu.lastavengers.resume;

import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@Profile({"production", "render"})
final class ProductionSettings {
    ProductionSettings(Environment env) {
        boolean hosted = env.matchesProfiles("render");
        if (!env.matchesProfiles("postgres & production") ||
                !env.getProperty("resume.mail-enabled", Boolean.class, false) ||
                !env.getProperty("server.servlet.session.cookie.secure", Boolean.class, false)) {
            throw new IllegalStateException("Production requires PostgreSQL, mail verification and secure cookies.");
        }
        require(env, "spring.datasource.password", "resume.mail-from");
        if (hosted) {
            require(env, "spring.datasource.username", "BREVO_API_KEY", "RENDER_EXTERNAL_HOSTNAME");
            if (env.matchesProfiles("delivery") ||
                    !env.getProperty("resume.browser-reader", Boolean.class, false) ||
                    env.getProperty("spring.servlet.multipart.enabled", Boolean.class, true)) {
                throw new IllegalStateException("Render requires HTTPS mail and browser-only file reading.");
            }
            if (!env.getProperty("spring.datasource.url", "").matches(
                    "jdbc:postgresql://[a-zA-Z0-9.-]+[.]neon[.]tech:5432/[a-zA-Z0-9_-]+[?]sslmode=verify-full" +
                    "&sslfactory=org[.]postgresql[.]ssl[.]DefaultJavaSSLFactory&connectTimeout=10&socketTimeout=30")) {
                throw new IllegalStateException("Use a Neon hostname and database with verified TLS.");
            }
            if (env.getProperty("github.client-id", "").isBlank() != env.getProperty("github.client-secret", "").isBlank()) {
                throw new IllegalStateException("Set both GitHub OAuth credentials together.");
            }
        } else {
            if (!env.matchesProfiles("delivery") || !"/ipc/reader.sock".equals(System.getenv("RESUME_READER_SOCKET"))) {
                throw new IllegalStateException("Production requires mail delivery and the isolated reader socket.");
            }
            require(env, "spring.mail.host", "spring.mail.username", "spring.mail.password",
                    "github.client-id", "github.client-secret");
        }
        String host = env.getProperty("RESUME_DOMAIN", "");
        if (!host.matches("(?i)[a-z0-9-]+(?:[.][a-z0-9-]+)*") ||
                (hosted && !host.equals(env.getProperty("RENDER_EXTERNAL_HOSTNAME"))) ||
                !("https://" + host + "/github/callback").equals(env.getProperty("github.callback-url"))) {
            throw new IllegalStateException("Configure the HTTPS callback on the production domain.");
        }
    }

    private static void require(Environment env, String... keys) {
        for (String key : keys) {
            if (env.getProperty(key, "").isBlank()) throw new IllegalStateException("Missing production setting " + key);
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
