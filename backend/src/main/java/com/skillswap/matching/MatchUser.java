package com.skillswap.matching;
import com.skillswap.entity.LearningMode;
/** Internal projection. Timezone is used for calculation and never serialized. */
public record MatchUser(Long id,String username,String displayName,String bio,String timezone,LearningMode learningMode) {}
