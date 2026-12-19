package com.skillswap.dto;

import com.skillswap.entity.*;
import jakarta.validation.constraints.*;
import java.time.Instant;

public record ReviewResponse(Long id, Long exchangeId, Long authorId, Long recipientId, int rating, String comment, Instant createdAt, Instant updatedAt) {}

