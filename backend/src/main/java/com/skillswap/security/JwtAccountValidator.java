package com.skillswap.security;

import com.skillswap.repository.UserRepository;
import java.util.List;
import org.springframework.dao.DataAccessException;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

@Component
public class JwtAccountValidator implements OAuth2TokenValidator<Jwt> {
    private final UserRepository users;
    public JwtAccountValidator(UserRepository users) { this.users = users; }
    @Override public OAuth2TokenValidatorResult validate(Jwt jwt) {
        try {
            if (jwt.getExpiresAt() == null || jwt.getSubject() == null) return invalid();
            long id = Long.parseLong(jwt.getSubject());
            Object version = jwt.getClaims().get("ver");
            List<String> roles = jwt.getClaimAsStringList("roles");
            if (!(version instanceof Number n) || roles == null) return invalid();
            return users.findWithRoleById(id).filter(u -> u.isActive() && u.getTokenVersion() == n.longValue()
                && roles.equals(List.of(u.getRole().getName().name()))).isPresent()
                ? OAuth2TokenValidatorResult.success() : invalid();
        } catch (RuntimeException exception) { return invalid(); }
    }
    private static OAuth2TokenValidatorResult invalid() {
        return OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Invalid access token", null));
    }
}

