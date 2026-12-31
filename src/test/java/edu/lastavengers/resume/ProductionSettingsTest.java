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
