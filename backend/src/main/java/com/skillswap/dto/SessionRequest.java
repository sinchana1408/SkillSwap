package com.skillswap.dto;

import com.skillswap.entity.*;
import jakarta.validation.constraints.*;
import java.time.Instant;

public record SessionRequest(@NotNull @Future Instant startsAt, @NotNull @Future Instant endsAt) {
    @AssertTrue(message = "end must follow start")
    public boolean isTimeRangeValid() { return startsAt == null || endsAt == null || endsAt.isAfter(startsAt); }
}

