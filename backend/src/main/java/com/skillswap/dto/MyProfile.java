package com.skillswap.dto;
import com.skillswap.entity.LearningMode;
import java.util.*;
public record MyProfile(Long id,String fullName,String displayName,String username,String email,String bio,String timezone,
    Set<String> languages,LearningMode preferredLearningMode,String avatarInitials,Double averageRating,
    long totalReviewCount,long completedSessionCount,int profileCompletionPercentage,List<String> roles) {}
