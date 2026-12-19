package com.skillswap.dto;
import com.skillswap.matching.MatchType;
import java.math.BigDecimal;
import java.util.List;
public record MatchRecommendationDTO(Long userId,String username,String displayName,String bio,String avatarInitials,
    List<MatchedSkillDTO> teachingSkills,List<MatchedSkillDTO> learningSkills,
    List<MatchedSkillDTO> matchedTeachingSkills,List<MatchedSkillDTO> matchedLearningSkills,
    MatchType matchType,BigDecimal score,String label,MatchScoreBreakdownDTO breakdown,
    CommonAvailabilityDTO commonAvailability,Double averageRating,long totalReviewCount,long completedSessionCount,
    String explanation) {}
