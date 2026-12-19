package com.skillswap.dto;
import com.skillswap.entity.RescheduleStatus;
import java.time.Instant;
public record RescheduleView(Long id,Long proposerId,Instant startsAt,Instant endsAt,String timezone,
    RescheduleStatus status,Instant createdAt,Instant decidedAt,Instant previousStart,Instant previousEnd,String previousTimezone) {}

