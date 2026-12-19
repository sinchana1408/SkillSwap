package com.skillswap.dto;
import com.skillswap.entity.*;
import jakarta.validation.constraints.*;
public record SkillAssignment(@NotNull @Positive Long skillId,@NotNull SkillType type,@NotNull Proficiency currentProficiency,
    @Size(max=1000) String experienceDescription,@Min(0) @Max(80) Integer yearsExperience,
    Proficiency desiredProficiency,@Size(max=1000) String learningObjective) {}
