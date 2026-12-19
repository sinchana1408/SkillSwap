package com.skillswap.dto;

import jakarta.validation.constraints.*;
import com.skillswap.security.StrongPassword;
import java.time.Instant;
import java.util.List;

public record AuthResponse(String accessToken, Instant expiresAt, AccountProfile user) {
    @Override public String toString() { return "AuthResponse[redacted]"; }
}

