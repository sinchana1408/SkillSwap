package com.skillswap.dto;
import com.skillswap.entity.ReviewerRole;
import java.time.Instant;
public record EligibleReview(Long sessionId,Long exchangeId,Long skillId,String skillName,Long recipientId,
    String recipientName,ReviewerRole role,Instant completedAt) {}
