package com.skillswap.dto;

import com.skillswap.entity.*;
import jakarta.validation.constraints.*;
import java.time.Instant;

public record UserSkillResponse(Long userId, Long skillId, SkillType type, int proficiency, Instant createdAt, Instant updatedAt) {}

