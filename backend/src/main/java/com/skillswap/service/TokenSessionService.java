package com.skillswap.service;

import com.skillswap.config.SecuritySettings;
import com.skillswap.dto.*;
import com.skillswap.entity.*;
import com.skillswap.exception.AuthException;
import com.skillswap.repository.*;
import com.skillswap.security.AccountPrincipal;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TokenSessionService {
    public record Grant(AuthResponse response, String refresh, LocalDateTime expiresAt) {
        @Override public String toString() { return "Grant[redacted]"; }
    }
    private final UserRepository users;
    private final RefreshTokenRepository tokens;
    private final JwtTokenService jwt;
    private final SecuritySettings settings;
    private final SecureRandom random = new SecureRandom();
    public TokenSessionService(UserRepository users, RefreshTokenRepository tokens, JwtTokenService jwt, SecuritySettings settings) {
        this.users = users; this.tokens = tokens; this.jwt = jwt; this.settings = settings;
    }
    @Transactional
    public Grant start(AccountPrincipal principal) {
        User user = users.lockById(principal.id()).filter(u -> u.isActive() && u.getTokenVersion() == principal.version())
            .orElseThrow(AuthException::new);
        return issue(user, UUID.randomUUID().toString(), now().plusSeconds(settings.refreshSeconds));
    }
    @Transactional
    public Grant rotate(String raw) {
        if (raw == null || raw.length() > 128) return null;
        String hash = hash(raw);
        Optional<Long> id = tokens.findUserIdByHash(hash);
        if (id.isEmpty()) return null;
        User user = users.lockById(id.get()).orElse(null);
        RefreshToken token = tokens.findLockedByHash(hash).orElse(null);
        if (user == null || token == null) return null;
        LocalDateTime now = now();
        if (!user.isActive() || token.getRevokedAt() != null || !token.getExpiresAt().isAfter(now)) {
            tokens.revokeFamily(token.getFamilyId(), now);
            return null;
        }
        token.revoke(now);
        return issue(user, token.getFamilyId(), token.getExpiresAt());
    }
    @Transactional
    public void logout(long id, String raw) {
        if (raw == null || raw.length() > 128) return;
        users.lockById(id).orElseThrow(AuthException::new);
        RefreshToken token = tokens.findLockedByHash(hash(raw)).orElse(null);
        if (token != null && token.getUser().getId().equals(id)) tokens.revokeFamily(token.getFamilyId(), now());
    }
    private Grant issue(User user, String family, LocalDateTime expires) {
        byte[] bytes = new byte[32]; random.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        tokens.save(new RefreshToken(user, hash(raw), family, expires, null));
        AccessToken access = jwt.issue(user);
        return new Grant(new AuthResponse(access.value(), access.expiresAt(), AccountService.profileOf(user)), raw, expires);
    }
    private static LocalDateTime now() { return LocalDateTime.now(ZoneOffset.UTC); }
    private static String hash(String raw) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
}

