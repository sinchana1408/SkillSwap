package com.skillswap.dto;

import jakarta.validation.constraints.*;
import com.skillswap.security.StrongPassword;
import java.time.Instant;
import java.util.List;

public record RegisterRequest(@NotBlank @Size(max = 100) String fullName, @NotBlank @Pattern(regexp = "[A-Za-z0-9_]{3,32}") String username, @NotBlank @Email @Size(max = 254) String email, @StrongPassword String password, @NotBlank @Size(max = 72) String confirmPassword) {
    @Override public String toString() { return "RegisterRequest[redacted]"; }
}

