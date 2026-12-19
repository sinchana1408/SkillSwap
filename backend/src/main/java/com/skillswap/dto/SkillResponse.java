package com.skillswap.dto;

import com.skillswap.entity.*;
import jakarta.validation.constraints.*;
import java.time.Instant;

public record SkillResponse(Long id, String name, Long categoryId, Instant createdAt, Instant updatedAt) {}

