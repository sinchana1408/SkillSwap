package com.skillswap.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;

/** Reject development-only settings when a production profile is explicitly selected. */
@Configuration
@Profile({"prod", "production"})
public class ProductionConfigurationGuard {
    public ProductionConfigurationGuard(Environment environment) {
        validate(environment);
    }

    static void validate(Environment environment) {
        if (environment.acceptsProfiles(Profiles.of("local", "test", "docker-local", "local-admin", "docker-admin", "scheduling-e2e"))) {
            throw new IllegalStateException("Development profiles are forbidden in production.");
        }
        String url = environment.getProperty("DB_URL", "");
        if (!url.startsWith("jdbc:mysql:") || environment.getProperty("DB_USERNAME", "").isBlank()
                || environment.getProperty("DB_PASSWORD", "").isBlank()
                || environment.getProperty("JWT_SECRET", "").getBytes(java.nio.charset.StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("Production requires explicit MySQL credentials and a strong JWT secret.");
        }
        if (!environment.getProperty("app.security.cookie-secure", Boolean.class, true)
                || environment.getProperty("springdoc.api-docs.enabled", Boolean.class, false)
                || environment.getProperty("springdoc.swagger-ui.enabled", Boolean.class, false)) {
            throw new IllegalStateException("Production requires secure cookies and disabled API documentation.");
        }
    }
}
