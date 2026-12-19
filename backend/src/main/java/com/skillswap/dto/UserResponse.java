package com.skillswap.dto;

import com.skillswap.entity.*;
import jakarta.validation.constraints.*;
import java.time.Instant;

public record UserResponse(Long id, String displayName, String bio, Instant createdAt, Instant updatedAt) {}

