package com.skillswap.service;

import com.skillswap.dto.LoginRequest;
import com.skillswap.exception.AuthException;
import com.skillswap.security.AccountPrincipal;
import org.springframework.security.authentication.*;
import org.springframework.stereotype.Service;

@Service
public class LoginService {
    private final AuthenticationManager authentication;
    private final TokenSessionService sessions;
    public LoginService(AuthenticationManager authentication, TokenSessionService sessions) {
        this.authentication = authentication; this.sessions = sessions;
    }
    public TokenSessionService.Grant login(LoginRequest request) {
        try {
            var result = authentication.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(
                com.skillswap.util.EmailNormalizer.normalize(request.email()), request.password()));
            return sessions.start((AccountPrincipal) result.getPrincipal());
        } catch (org.springframework.security.core.AuthenticationException e) { throw new AuthException(); }
    }
}

