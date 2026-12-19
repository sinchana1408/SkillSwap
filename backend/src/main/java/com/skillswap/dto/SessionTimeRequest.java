package com.skillswap.dto;
import jakarta.validation.constraints.*;
import java.time.LocalDateTime;
public record SessionTimeRequest(@NotNull LocalDateTime localStart,@Size(max=10) String offset,
    @NotBlank @Size(max=64) String timezone,@NotNull @Positive Integer durationMinutes,
    boolean acknowledgeUnknownAvailability) {}

