package com.skillswap.dto;

import jakarta.validation.constraints.*;
import com.skillswap.security.StrongPassword;
import java.time.Instant;
import java.util.List;

public record LoginRequest(@NotBlank @Email @Size(max = 254) String email, @NotBlank @Size(max = 72) String password) {
    @Override public String toString() { return "LoginRequest[redacted]"; }
}

