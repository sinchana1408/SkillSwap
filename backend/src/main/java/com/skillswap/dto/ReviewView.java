package com.skillswap.dto;
import com.skillswap.entity.*;
import java.time.Instant;
import java.util.Set;
public record ReviewView(Long id,Long sessionId,Long exchangeId,Long skillId,String skillName,
    Long authorId,String authorName,Long recipientId,String recipientName,ReviewerRole reviewerRole,
    int overall,Integer knowledge,Integer communication,Integer punctuality,Integer teaching,
    Set<FeedbackCategory> feedback,ReviewStatus status,Instant createdAt,Instant updatedAt,long version) {}
