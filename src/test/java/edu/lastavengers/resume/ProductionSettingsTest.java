package edu.lastavengers.resume;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import static org.junit.jupiter.api.Assertions.*;

class ProductionSettingsTest {
    @Test
    void incompleteProductionConfigurationStopsStartup() {
        var env = new MockEnvironment();
        env.setActiveProfiles("production");
        assertThrows(IllegalStateException.class, () -> new ProductionSettings(env));
    }

    @Test
    void hostedDemoRequiresVerifiedTransportAndLocalDocumentReading() {
        var env = new MockEnvironment().withProperty("resume.mail-enabled", "true")
                .withProperty("resume.mail-from", "sender@example.org").withProperty("BREVO_API_KEY", "example")
                .withProperty("server.servlet.session.cookie.secure", "true")
                .withProperty("spring.datasource.username", "sample").withProperty("spring.datasource.password", "demo")
                .withProperty("resume.browser-reader", "true").withProperty("spring.servlet.multipart.enabled", "false")
                .withProperty("RENDER_EXTERNAL_HOSTNAME", "sample.onrender.com")
                .withProperty("RESUME_DOMAIN", "sample.onrender.com")
                .withProperty("github.callback-url", "https://sample.onrender.com/github/callback");
        env.setActiveProfiles("postgres", "production", "render");
        String url = "jdbc:postgresql://ep-sample.ap-southeast-1.aws.neon.tech:5432/neondb?sslmode=verify-full"
                + "&sslfactory=org.postgresql.ssl.DefaultJavaSSLFactory&connectTimeout=10&socketTimeout=30";
        env.setProperty("spring.datasource.url", url);
        assertDoesNotThrow(() -> new ProductionSettings(env));
        for (String key : new String[]{"BREVO_API_KEY", "resume.mail-from", "spring.datasource.password"}) {
            String value = env.getProperty(key);
            env.setProperty(key, " ");
            assertThrows(IllegalStateException.class, () -> new ProductionSettings(env));
            env.setProperty(key, value);
        }
        env.setProperty("spring.servlet.multipart.enabled", "true");
        assertThrows(IllegalStateException.class, () -> new ProductionSettings(env));
        env.setProperty("spring.servlet.multipart.enabled", "false");
        env.setProperty("spring.datasource.url", url.replace("verify-full", "disable"));
        assertThrows(IllegalStateException.class, () -> new ProductionSettings(env));
    }

    @Test
    void shortDemoCredentialsCannotBeReusedInProduction() {
        var local = PasswordEncoderFactories.createDelegatingPasswordEncoder();
        var production = ProductionSettings.protect(local);
        assertFalse(production.matches("1", local.encode("1")));
        assertThrows(IllegalArgumentException.class, () -> production.encode("1"));
        assertTrue(ProductionSettings.tooShort("😀".repeat(14)));
        String phrase = "a long unique sample";
        assertTrue(production.matches(phrase, production.encode(phrase)));
    }
}
