package com.skillswap.config;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import static org.junit.jupiter.api.Assertions.*;

class ProductionConfigurationGuardTest {
    private MockEnvironment production() {
        var env = new MockEnvironment()
            .withProperty("DB_URL", "jdbc:mysql://127.0.0.1/skillswap")
            .withProperty("DB_USERNAME", "test_user")
            .withProperty("DB_PASSWORD", UUID.randomUUID().toString())
            .withProperty("JWT_SECRET", UUID.randomUUID().toString())
            .withProperty("app.security.cookie-secure", "true")
            .withProperty("springdoc.api-docs.enabled", "false")
            .withProperty("springdoc.swagger-ui.enabled", "false");
        env.setActiveProfiles("prod");
        return env;
    }
    @Test void acceptsExplicitSecureConfiguration() {
        assertDoesNotThrow(() -> ProductionConfigurationGuard.validate(production()));
    }
    @Test void rejectsDevelopmentProfilesAndMissingSecrets() {
        var env = production();
        env.setActiveProfiles("prod", "local");
        assertThrows(IllegalStateException.class, () -> ProductionConfigurationGuard.validate(env));
        var missing = production().withProperty("JWT_SECRET", "");
        assertThrows(IllegalStateException.class, () -> ProductionConfigurationGuard.validate(missing));
        var h2 = production().withProperty("DB_URL", "jdbc:h2:mem:test");
        assertThrows(IllegalStateException.class, () -> ProductionConfigurationGuard.validate(h2));
    }
    @Test void rejectsInsecureCookiesAndPublicDocumentation() {
        var insecure = production().withProperty("app.security.cookie-secure", "false");
        assertThrows(IllegalStateException.class, () -> ProductionConfigurationGuard.validate(insecure));
        var docs = production().withProperty("springdoc.api-docs.enabled", "true");
        assertThrows(IllegalStateException.class, () -> ProductionConfigurationGuard.validate(docs));
    }
}
