package com.skillswap.matching;
import java.time.*;
public record WeeklyInterval(DayOfWeek day,LocalTime start,LocalTime end) {}
