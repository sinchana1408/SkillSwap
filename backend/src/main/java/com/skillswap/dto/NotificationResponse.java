package com.skillswap.dto;
import java.time.Instant;
public record NotificationResponse(Long id,Long exchangeId,Long sessionId,String type,String message,Instant readAt,
    Instant createdAt,Instant updatedAt,String title,String resourceType,Long resourceId) {}
