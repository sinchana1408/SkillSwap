package com.skillswap.config;

import java.util.Arrays;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class SecuritySettings {
    public final String issuer, audience;
    public final long accessSeconds, refreshSeconds;
    public final boolean cookieSecure;
    public final int requestsPerMinute;
    public final List<String> origins;

    public SecuritySettings(@Value("${app.jwt.issuer}") String issuer,
            @Value("${app.jwt.audience}") String audience,
            @Value("${app.jwt.access-seconds}") long accessSeconds,
            @Value("${app.jwt.refresh-seconds}") long refreshSeconds,
            @Value("${app.security.cookie-secure}") boolean cookieSecure,
            @Value("${app.security.cors-origins:}") String origins,
            @Value("${app.security.auth-requests-per-minute}") int requestsPerMinute) {
        if (issuer.isBlank() || audience.isBlank() || accessSeconds < 1 || refreshSeconds < 1 || requestsPerMinute < 1)
            throw new IllegalArgumentException("Invalid security configuration");
        this.issuer = issuer; this.audience = audience;
        this.accessSeconds = accessSeconds; this.refreshSeconds = refreshSeconds;
        this.cookieSecure = cookieSecure; this.requestsPerMinute = requestsPerMinute;
        this.origins = Arrays.stream(origins.split(",")).map(String::strip).filter(s -> !s.isEmpty()).toList();
        if (this.origins.stream().anyMatch(s -> s.contains("*"))) throw new IllegalArgumentException("CORS wildcards are not allowed");
    }
}

