package com.skillswap.dto;
import com.skillswap.entity.ExchangeStatus;
import java.time.Instant;
public record ExchangeRequestResponse(Long id, ExchangeParticipant sender, ExchangeParticipant receiver,
    ExchangeSkill offeredSkill, ExchangeSkill requestedSkill, String introduction, ExchangeStatus status,
    String cancellationReason, long version, Instant createdAt, Instant updatedAt, Instant acceptedAt,
    Instant rejectedAt, Instant cancelledAt, Instant completedAt, Instant senderCompletionAt, Instant receiverCompletionAt) {}

