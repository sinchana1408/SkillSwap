package com.skillswap.dto;
import java.time.*;
import java.util.List;
public record AvailableSlots(boolean availabilityKnown,String timezone,Instant windowStart,Instant windowEnd,
    List<Slot> slots) {
    public record Slot(Instant startsAt,Instant endsAt,LocalDateTime localStart,String offset) {}
}

