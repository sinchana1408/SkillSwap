package com.skillswap.controller;

import com.skillswap.dto.*;
import com.skillswap.service.AccountService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users/me")
@SecurityRequirement(name = "bearerAuth")
public class UserController {
    private final AccountService accounts;
    private final com.skillswap.service.ProfileService profiles;
    @GetMapping @Operation(summary = "Read the authenticated user's profile")
    public ResponseEntity<MyProfile> profile(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(profiles.mine(Long.parseLong(jwt.getSubject())));
    }
    @PutMapping @Operation(summary = "Update the authenticated user's profile")
    public ResponseEntity<MyProfile> update(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody UserProfileRequest request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(profiles.update(Long.parseLong(jwt.getSubject()), request));
    }
    @PutMapping("/password") @Operation(summary = "Change password and revoke all refresh sessions")
    public ResponseEntity<Void> password(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PasswordChangeRequest request) {
        accounts.changePassword(Long.parseLong(jwt.getSubject()), request);
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE,
            ResponseCookie.from(AuthController.COOKIE, "").httpOnly(true)
                .secure(settings.cookieSecure).sameSite("Strict").path("/api/auth").maxAge(0).build().toString()).build();
    }
    private final com.skillswap.config.SecuritySettings settings;
    public UserController(AccountService accounts, com.skillswap.config.SecuritySettings settings, com.skillswap.service.ProfileService profiles) { this.accounts = accounts; this.settings = settings; this.profiles=profiles; }
}


