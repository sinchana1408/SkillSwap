package com.skillswap.service;

import com.skillswap.config.SecuritySettings;
import com.skillswap.entity.User;
import com.skillswap.dto.AccessToken;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;

@Service
public class JwtTokenService {
    private final JwtEncoder encoder;
    private final SecuritySettings settings;
    public JwtTokenService(JwtEncoder encoder, SecuritySettings settings) { this.encoder = encoder; this.settings = settings; }
    public AccessToken issue(User user) {
        Instant now = Instant.now(), expires = now.plusSeconds(settings.accessSeconds);
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer(settings.issuer).audience(List.of(settings.audience))
            .subject(user.getId().toString()).issuedAt(now).expiresAt(expires).id(UUID.randomUUID().toString())
            .claim("roles", List.of(user.getRole().getName().name())).claim("ver", user.getTokenVersion()).build();
        String token = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
        return new AccessToken(token, expires);
    }
}

