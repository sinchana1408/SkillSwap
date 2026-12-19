package com.skillswap.dto;
import com.skillswap.entity.LearningMode;
import java.util.*;
public record PublicProfile(Long id,String username,String displayName,String bio,String avatarInitials,
    Set<String> languages,LearningMode preferredLearningMode,List<SkillView> teachingSkills,
    List<SkillView> learningSkills,Double averageRating,long totalReviewCount,long completedSessionCount) {}
