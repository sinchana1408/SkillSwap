package com.skillswap.dto;
import com.skillswap.entity.SessionStatus;
import java.time.Instant;
import java.util.List;
public record SessionView(Long id,Long exchangeId,ExchangeParticipant proposer,ExchangeParticipant teacher,
    ExchangeParticipant learner,ExchangeSkill skill,String title,String objectives,Instant startsAt,Instant endsAt,
    Integer durationMinutes,String timezone,SessionStatus status,Instant createdAt,Instant updatedAt,
    Instant confirmedAt,Instant cancelledAt,Instant completedAt,String cancellationReason,
    Instant teacherCompletedAt,Instant learnerCompletedAt,long version,RescheduleView pendingReschedule,
    List<RescheduleView> rescheduleHistory) {}

