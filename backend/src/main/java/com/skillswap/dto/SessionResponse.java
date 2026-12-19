package com.skillswap.dto;

import com.skillswap.entity.*;
import jakarta.validation.constraints.*;
import java.time.Instant;

public record SessionResponse(Long id, Long exchangeId, Instant startsAt, Instant endsAt, SessionStatus status, Instant createdAt, Instant updatedAt) {}

