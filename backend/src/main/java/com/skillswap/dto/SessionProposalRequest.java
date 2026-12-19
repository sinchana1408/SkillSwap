package com.skillswap.dto;
import jakarta.validation.constraints.*;
import java.time.LocalDateTime;
public record SessionProposalRequest(@NotNull @Positive Long exchangeId,@NotNull @Positive Long teacherId,
    @NotNull @Positive Long learnerId,@NotNull @Positive Long skillId,@NotBlank @Size(max=120) String title,
    @NotBlank @Size(max=2000) String objectives,@NotNull LocalDateTime localStart,@Size(max=10) String offset,
    @NotBlank @Size(max=64) String timezone,@NotNull @Positive Integer durationMinutes,
    boolean acknowledgeUnknownAvailability) {}

