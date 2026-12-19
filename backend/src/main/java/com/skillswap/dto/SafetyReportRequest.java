package com.skillswap.dto;
import com.skillswap.entity.SafetyReport.*;
import jakarta.validation.constraints.*;
public record SafetyReportRequest(@NotNull Target target,@NotNull @Positive Long targetId,@NotNull Reason reason) {}
