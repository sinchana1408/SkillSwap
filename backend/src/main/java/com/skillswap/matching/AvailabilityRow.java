package com.skillswap.matching;
import java.time.*;
public record AvailabilityRow(Long userId,DayOfWeek day,LocalTime start,LocalTime end) {
    public WeeklyInterval interval() { return new WeeklyInterval(day,start,end); }
}
