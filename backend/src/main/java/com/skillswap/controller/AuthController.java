package com.skillswap.controller;

import com.skillswap.config.SecuritySettings;
import com.skillswap.dto.*;
import com.skillswap.exception.AuthException;
import com.skillswap.service.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.media.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.time.*;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    public static final String COOKIE = "skillswap_refresh";
    private final AccountService accounts;
    private final LoginService login;
    private final TokenSessionService sessions;
    private final SecuritySettings settings;
    private final CookieCsrfTokenRepository csrf;
    public AuthController(AccountService accounts, LoginService login, TokenSessionService sessions, SecuritySettings settings,
            CookieCsrfTokenRepository csrf) {
        this.accounts = accounts; this.login = login; this.sessions = sessions; this.settings = settings; this.csrf = csrf;
    }
    @GetMapping("/csrf") @Operation(summary = "Initialize the CSRF cookie")
    public ResponseEntity<Void> csrf(HttpServletRequest request, HttpServletResponse response) {
        if (csrf.loadToken(request) == null) csrf.saveToken(csrf.generateToken(request), request, response);
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }
    @PostMapping("/register")
    @Operation(summary = "Register a USER account", requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = RegisterRequest.class), examples = @ExampleObject(value =
            "{\"fullName\":\"Example Learner\",\"username\":\"example_learner\",\"email\":\"learner@example.test\",\"password\":\"<strong-password>\",\"confirmPassword\":\"<strong-password>\"}"))))
    public ResponseEntity<AccountProfile> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore()).body(accounts.register(request));
    }
    @PostMapping("/login")
    @Operation(summary = "Authenticate with email and password", requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = LoginRequest.class), examples = @ExampleObject(value =
            "{\"email\":\"learner@example.test\",\"password\":\"<password>\"}"))))
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) { return grant(login.login(request)); }

    @PostMapping("/refresh") @Operation(summary = "Rotate the refresh cookie and issue an access token")
    public ResponseEntity<AuthResponse> refresh(@CookieValue(name = COOKIE, required = false) String cookie) {
        var grant = sessions.rotate(cookie);
        if (grant == null) {
            // The expired cookie is cleared by the client on its next successful login.
            throw new AuthException();
        }
        return grant(grant);
    }
    @PostMapping("/logout") @Operation(summary = "Revoke the current refresh-token family")
    @SecurityRequirement(name = "bearerAuth")
    public ResponseEntity<Void> logout(@AuthenticationPrincipal Jwt jwt,
            @CookieValue(name = COOKIE, required = false) String cookie) {
        sessions.logout(Long.parseLong(jwt.getSubject()), cookie);
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cookie("", 0).toString()).build();
    }
    private ResponseEntity<AuthResponse> grant(TokenSessionService.Grant grant) {
        long seconds = Math.max(0, Duration.between(LocalDateTime.now(ZoneOffset.UTC), grant.expiresAt()).getSeconds());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .header(HttpHeaders.SET_COOKIE, cookie(grant.refresh(), seconds).toString()).body(grant.response());
    }
    private ResponseCookie cookie(String value, long seconds) {
        return ResponseCookie.from(COOKIE, value).httpOnly(true).secure(settings.cookieSecure).sameSite("Strict")
            .path("/api/auth").maxAge(seconds).build();
    }
}

