package com.skillswap.dto;

import jakarta.validation.constraints.*;
import com.skillswap.security.StrongPassword;
import java.time.Instant;
import java.util.List;

public record PasswordChangeRequest(@NotBlank @Size(max = 72) String currentPassword, @StrongPassword String newPassword, @NotBlank @Size(max = 72) String confirmPassword) {
    @Override public String toString() { return "PasswordChangeRequest[redacted]"; }
}

