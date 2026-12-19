package com.skillswap;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillswap.config.SecuritySettings;
import com.skillswap.entity.*;
import com.skillswap.repository.*;
import jakarta.servlet.http.Cookie;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthenticationIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired UserRepository users;
    @Autowired RoleRepository roles;
    @Autowired RefreshTokenRepository tokens;
    @Autowired PasswordEncoder passwords;
    @Autowired JwtEncoder encoder;
    @Autowired SecuritySettings settings;

    @Test void securityHeadersAndCorrelationArePresent() throws Exception {
        mvc.perform(get("/api/v1/system/status"))
            .andExpect(status().isOk())
            .andExpect(header().string("X-Content-Type-Options","nosniff"))
            .andExpect(header().string("X-Frame-Options","DENY"))
            .andExpect(header().string("Referrer-Policy","no-referrer"))
            .andExpect(header().exists("Permissions-Policy"))
            .andExpect(header().exists("X-Correlation-ID"));
    }

    @Test void readinessExposesOnlyStatusAndManagementEndpointsRemainProtected() throws Exception {
        mvc.perform(get("/actuator/health/readiness"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"))
            .andExpect(jsonPath("$.components").doesNotExist());
        mvc.perform(get("/actuator/health/liveness"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"));
        mvc.perform(get("/actuator/env")).andExpect(status().isUnauthorized());
    }

    record Fixture(String email, String username, String password) {}
    record Login(String access, String refresh) {}
    private Fixture fixture() {
        String id = UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        return new Fixture(id + "@example.test", "u_" + id, UUID.randomUUID() + "A!1");
    }
    private Map<String,Object> registration(Fixture f) {
        return new HashMap<>(Map.of("fullName", "Example Learner", "username", f.username(),
            "email", f.email().toUpperCase(Locale.ROOT), "password", f.password(), "confirmPassword", f.password()));
    }
    private ResultActions postJson(String path, Object body) throws Exception {
        return mvc.perform(post(path).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(body)));
    }
    private void register(Fixture f) throws Exception {
        postJson("/api/auth/register", registration(f)).andExpect(status().isCreated())
            .andExpect(jsonPath("$.roles[0]").value("ROLE_USER"))
            .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }
    private Login login(Fixture f) throws Exception {
        MvcResult result = postJson("/api/auth/login", Map.of("email", f.email(), "password", f.password()))
            .andExpect(status().isOk()).andExpect(jsonPath("$.expiresAt").exists()).andReturn();
        JsonNode data = json.readTree(result.getResponse().getContentAsByteArray());
        String cookie = result.getResponse().getHeader("Set-Cookie");
        assertNotNull(cookie);
        assertTrue(cookie.contains("HttpOnly") && cookie.contains("SameSite=Strict"));
        return new Login(data.get("accessToken").asText(), cookie.split(";", 2)[0].substring("skillswap_refresh=".length()));
    }
    private Cookie refresh(String value) { return new Cookie("skillswap_refresh", value); }
    private String bearer(String token) { return "Bearer " + token; }

    @Test void registrationValidationAndDuplicates() throws Exception {
        Fixture f = fixture(); register(f);
        postJson("/api/auth/register", registration(f)).andExpect(status().isConflict());
        var duplicateName = registration(fixture()); duplicateName.put("username", f.username().toUpperCase(Locale.ROOT));
        postJson("/api/auth/register", duplicateName).andExpect(status().isConflict());
        var invalidEmail = registration(fixture()); invalidEmail.put("email", "invalid");
        postJson("/api/auth/register", invalidEmail).andExpect(status().isBadRequest());
        var weak = registration(fixture()); weak.put("password", "short"); weak.put("confirmPassword", "short");
        postJson("/api/auth/register", weak).andExpect(status().isBadRequest());
        var mismatch = registration(fixture()); mismatch.put("confirmPassword", UUID.randomUUID().toString());
        postJson("/api/auth/register", mismatch).andExpect(status().isBadRequest());
        var escalation = registration(fixture()); escalation.put("role", "ADMIN");
        postJson("/api/auth/register", escalation).andExpect(status().isBadRequest());
    }

    @Test void loginAndTokenValidation() throws Exception {
        Fixture f = fixture(); register(f);
        postJson("/api/auth/login", Map.of("email", f.email(), "password", UUID.randomUUID().toString()))
            .andExpect(status().isUnauthorized());
        Login session = login(f);
        mvc.perform(get("/api/users/me").header("Authorization", bearer(session.access())))
            .andExpect(status().isOk()).andExpect(jsonPath("$.email").value(f.email()));
        mvc.perform(get("/api/users/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/users/me").header("Authorization", "Bearer malformed")).andExpect(status().isUnauthorized());
        String[] parts = session.access().split("\\.");
        char first = parts[2].charAt(0);
        String broken = parts[0] + "." + parts[1] + "." + (first == 'A' ? 'B' : 'A') + parts[2].substring(1);
        mvc.perform(get("/api/users/me").header("Authorization", bearer(broken))).andExpect(status().isUnauthorized());
        User user = users.findByEmail(f.email()).orElseThrow();
        for (String kind : List.of("expired", "issuer", "audience")) {
            Instant now = Instant.now();
            var claims = JwtClaimsSet.builder().issuer(kind.equals("issuer") ? "other" : settings.issuer)
                .audience(List.of(kind.equals("audience") ? "other" : settings.audience))
                .subject(user.getId().toString()).issuedAt(now.minusSeconds(900))
                .expiresAt(kind.equals("expired") ? now.minusSeconds(10) : now.plusSeconds(60))
                .claim("roles", List.of("USER")).claim("ver", user.getTokenVersion()).build();
            String invalid = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
            mvc.perform(get("/api/users/me").header("Authorization", bearer(invalid))).andExpect(status().isUnauthorized());
        }
        user.setActive(false); users.saveAndFlush(user);
        postJson("/api/auth/login", Map.of("email", f.email(), "password", f.password())).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/users/me").header("Authorization", bearer(session.access()))).andExpect(status().isUnauthorized());
    }

    @Test void refreshRotationReuseAndLogout() throws Exception {
        Fixture f = fixture(); register(f); Login first = login(f);
        String expired = UUID.randomUUID().toString();
        String hash = java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
            .digest(expired.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        tokens.saveAndFlush(new RefreshToken(users.findByEmail(f.email()).orElseThrow(), hash, UUID.randomUUID().toString(),
            java.time.LocalDateTime.now(java.time.ZoneOffset.UTC).minusMinutes(1), null));
        mvc.perform(post("/api/auth/refresh").with(csrf()).cookie(refresh(expired))).andExpect(status().isUnauthorized());
        MvcResult rotated = mvc.perform(post("/api/auth/refresh").with(csrf()).cookie(refresh(first.refresh())))
            .andExpect(status().isOk()).andReturn();
        String header = rotated.getResponse().getHeader("Set-Cookie");
        String second = header.split(";", 2)[0].substring("skillswap_refresh=".length());
        assertNotEquals(first.refresh(), second);
        mvc.perform(post("/api/auth/refresh").with(csrf()).cookie(refresh(first.refresh()))).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/refresh").with(csrf()).cookie(refresh(second))).andExpect(status().isUnauthorized());
        Login fresh = login(f);
        mvc.perform(post("/api/auth/logout").with(csrf()).header("Authorization", bearer(fresh.access())).cookie(refresh(fresh.refresh())))
            .andExpect(status().isNoContent());
        mvc.perform(post("/api/auth/refresh").with(csrf()).cookie(refresh(fresh.refresh()))).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/users/me").header("Authorization", bearer(fresh.access()))).andExpect(status().isOk());
    }

    @Test void profilePasswordAndAuthorization() throws Exception {
        Fixture f = fixture(); register(f); Login session = login(f);
        mvc.perform(get("/api/admin/status").header("Authorization", bearer(session.access()))).andExpect(status().isForbidden());
        var profile = Map.of("displayName", "Updated Name", "bio", "Learning", "timezone", "UTC");
        mvc.perform(put("/api/users/me").with(csrf()).header("Authorization", bearer(session.access()))
            .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(profile)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.fullName").value("Updated Name"));
        String next = UUID.randomUUID() + "B!2";
        var change = Map.of("currentPassword", f.password(), "newPassword", next, "confirmPassword", next);
        mvc.perform(put("/api/users/me/password").with(csrf()).header("Authorization", bearer(session.access()))
            .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(change))).andExpect(status().isNoContent());
        mvc.perform(get("/api/users/me").header("Authorization", bearer(session.access()))).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/refresh").with(csrf()).cookie(refresh(session.refresh()))).andExpect(status().isUnauthorized());
        postJson("/api/auth/login", Map.of("email", f.email(), "password", f.password())).andExpect(status().isUnauthorized());
        postJson("/api/auth/login", Map.of("email", f.email(), "password", next)).andExpect(status().isOk());

        Fixture admin = fixture();
        users.saveAndFlush(new User(admin.email(), admin.username(), passwords.encode(admin.password()), "Test Admin", null, "UTC",
            roles.findById(UserRole.ADMIN).orElseThrow()));
        Login adminSession = login(admin);
        mvc.perform(get("/api/admin/status").header("Authorization", bearer(adminSession.access()))).andExpect(status().isOk());
    }

    @Test void csrfAndCorsAreEnforced() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsBytes(Map.of("email", "nobody@example.test", "password", "invalid"))))
            .andExpect(status().isForbidden());
        MvcResult csrf = mvc.perform(get("/api/auth/csrf")).andExpect(status().isNoContent()).andReturn();
        assertTrue(csrf.getResponse().getCookie("XSRF-TOKEN") != null || csrf.getResponse().getHeader("Set-Cookie") != null);
        mvc.perform(options("/api/auth/login").header("Origin", "http://localhost:5173")
            .header("Access-Control-Request-Method", "POST").header("Access-Control-Request-Headers", "content-type,x-xsrf-token"))
            .andExpect(status().isOk()).andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
        mvc.perform(options("/api/auth/login").header("Origin", "https://untrusted.example")
            .header("Access-Control-Request-Method", "POST")).andExpect(status().isForbidden());
    }
}

