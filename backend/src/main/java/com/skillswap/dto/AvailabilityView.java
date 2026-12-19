package com.skillswap.dto;
import java.time.*;
public record AvailabilityView(Long id,DayOfWeek dayOfWeek,LocalTime startTime,LocalTime endTime,String timezone) {}
