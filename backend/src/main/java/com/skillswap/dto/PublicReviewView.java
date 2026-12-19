package com.skillswap.dto;
import com.skillswap.entity.*;
import java.time.Instant;
import java.util.Set;
public record PublicReviewView(Long id,Long skillId,String skillName,String authorName,ReviewerRole reviewerRole,
    int overall,Integer knowledge,Integer communication,Integer punctuality,Integer teaching,
    Set<FeedbackCategory> feedback,Instant createdAt) {}
