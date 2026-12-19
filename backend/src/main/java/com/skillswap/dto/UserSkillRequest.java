package com.skillswap.dto;

import com.skillswap.entity.*;
import jakarta.validation.constraints.*;
import java.time.Instant;

public record UserSkillRequest(@NotNull @Positive Long skillId, @NotNull SkillType type, @Min(1) @Max(5) int proficiency) {}

