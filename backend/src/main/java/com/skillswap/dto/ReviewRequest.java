package com.skillswap.dto;
import com.skillswap.entity.FeedbackCategory;
import jakarta.validation.constraints.*;
import java.util.Set;
public record ReviewRequest(@NotNull @Positive Long sessionId,
    @Min(1) @Max(5) int overall,@Min(1) @Max(5) int knowledge,
    @Min(1) @Max(5) int communication,@Min(1) @Max(5) int punctuality,
    @Min(1) @Max(5) Integer teaching,@NotNull @Size(max=6) Set<@NotNull FeedbackCategory> feedback) {}
