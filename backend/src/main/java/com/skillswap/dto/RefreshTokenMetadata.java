package com.skillswap.dto;

import com.skillswap.entity.*;
import jakarta.validation.constraints.*;
import java.time.Instant;

public record RefreshTokenMetadata(Long id, Instant expiresAt, Instant revokedAt) {}

