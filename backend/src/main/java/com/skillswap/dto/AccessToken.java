package com.skillswap.dto;

import jakarta.validation.constraints.*;
import com.skillswap.security.StrongPassword;
import java.time.Instant;
import java.util.List;

public record AccessToken(String value, Instant expiresAt) {
    @Override public String toString() { return "AccessToken[redacted]"; }
}

