package com.skillswap.dto;
import java.time.Instant;
import java.util.List;
public record CommonAvailabilityDTO(boolean known,Instant windowStart,Instant windowEnd,long overlapMinutes,
                                    List<Interval> intervals) {
    public record Interval(Instant start,Instant end) {}
}
