package com.skillswap.service;

import com.skillswap.dto.*;
import com.skillswap.entity.User;
import com.skillswap.exception.*;
import com.skillswap.repository.*;
import java.util.List;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {
    private final UserRepository users;
    private final RoleRepository roles;
    private final RefreshTokenRepository tokens;
    private final PasswordEncoder passwords;
    public AccountService(UserRepository users, RoleRepository roles, RefreshTokenRepository tokens, PasswordEncoder passwords) {
        this.users = users; this.roles = roles; this.tokens = tokens; this.passwords = passwords;
    }
    @Transactional
    public AccountProfile register(RegisterRequest request) {
        if (!request.password().equals(request.confirmPassword())) throw new InvalidRequestException("Password confirmation does not match.");
        String email = com.skillswap.util.EmailNormalizer.normalize(request.email());
        String username = request.username().strip().toLowerCase(java.util.Locale.ROOT);
        if (users.existsByEmail(email) || users.existsByUsername(username)) throw new RequestConflictException();
        var role = roles.findById(com.skillswap.entity.UserRole.USER).orElseThrow();
        User user = users.save(new User(email, username, passwords.encode(request.password()), request.fullName().strip(), null, "UTC", role));
        return profileOf(user);
    }
    @PreAuthorize("hasAnyRole('USER','ADMIN')") @Transactional(readOnly = true)
    public AccountProfile profile(long id) {
        return profileOf(users.findWithRoleById(id).filter(User::isActive).orElseThrow(AuthException::new));
    }
    @PreAuthorize("hasAnyRole('USER','ADMIN')") @Transactional
    public AccountProfile update(long id, UserProfileRequest request) {
        User user = users.lockById(id).filter(User::isActive).orElseThrow(AuthException::new);
        user.updateProfile(request.displayName().strip(), request.bio(), request.timezone());
        return profileOf(user);
    }
    @PreAuthorize("hasAnyRole('USER','ADMIN')") @Transactional
    public void changePassword(long id, PasswordChangeRequest request) {
        User user = users.lockById(id).filter(User::isActive).orElseThrow(AuthException::new);
        if (!passwords.matches(request.currentPassword(), user.getPasswordHash())) throw new AuthException();
        if (!request.newPassword().equals(request.confirmPassword())) throw new InvalidRequestException("Password confirmation does not match.");
        if (passwords.matches(request.newPassword(), user.getPasswordHash())) throw new InvalidRequestException("Choose a different password.");
        user.changePassword(passwords.encode(request.newPassword()));
        tokens.revokeUser(id, java.time.LocalDateTime.now(java.time.ZoneOffset.UTC));
    }
    public static AccountProfile profileOf(User user) {
        return new AccountProfile(user.getId(), user.getDisplayName(), user.getUsername(), user.getEmail(),
            user.getBio(), user.getTimezone(), List.of("ROLE_" + user.getRole().getName().name()));
    }
}

