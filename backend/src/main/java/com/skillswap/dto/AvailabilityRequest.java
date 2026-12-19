package com.skillswap.dto;
import jakarta.validation.constraints.*;
import java.time.*;
public record AvailabilityRequest(@NotNull DayOfWeek dayOfWeek,@NotNull LocalTime startTime,@NotNull LocalTime endTime) {
    @AssertTrue(message="start time must precede end time")
    public boolean isTimeValid() { return startTime==null || endTime==null || startTime.isBefore(endTime); }
}
