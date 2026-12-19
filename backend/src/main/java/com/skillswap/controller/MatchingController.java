package com.skillswap.controller;
import com.skillswap.dto.*;
import com.skillswap.entity.LearningMode;
import com.skillswap.matching.MatchType;
import com.skillswap.service.SkillMatchingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/matches") @Validated @SecurityRequirement(name="bearerAuth")
public class MatchingController {
    private final SkillMatchingService matching;
    public MatchingController(SkillMatchingService matching) { this.matching=matching; }
    @GetMapping @Operation(summary="Rank skill exchange recommendations for the current user",
        description="Mutual matches precede one-way matches. Scores are descriptive, not probabilities.")
    public PageResponse<MatchRecommendationDTO> list(@AuthenticationPrincipal Jwt jwt,
        @RequestParam(defaultValue="0") @Min(0) @Max(1000) int page,
        @RequestParam(defaultValue="20") @Min(1) @Max(100) int size,
        @RequestParam(required=false) @DecimalMin("0") @DecimalMax("100") BigDecimal minScore,
        @RequestParam(required=false) MatchType matchType,
        @RequestParam(required=false) @Positive Long categoryId,
        @RequestParam(required=false) @Positive Long skillId,
        @RequestParam(required=false) LearningMode learningMode) {
        return matching.recommend(Long.parseLong(jwt.getSubject()),page,size,minScore,matchType,categoryId,skillId,learningMode);
    }
    @GetMapping("/{userId}") @Operation(summary="Explain one eligible candidate recommendation")
    public MatchRecommendationDTO detail(@AuthenticationPrincipal Jwt jwt,@PathVariable @Positive long userId) {
        return matching.detail(Long.parseLong(jwt.getSubject()),userId);
    }
}
