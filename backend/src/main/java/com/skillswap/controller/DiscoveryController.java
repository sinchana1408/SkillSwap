package com.skillswap.controller;
import com.skillswap.dto.*;
import com.skillswap.entity.*;
import com.skillswap.service.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.constraints.*;
import org.springframework.data.domain.Sort;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;

@RestController @RequestMapping("/api/users") @Validated @SecurityRequirement(name="bearerAuth")
public class DiscoveryController {
    private final DiscoveryService discovery; private final ProfileService profiles; private final SafetyService safety;
    public DiscoveryController(DiscoveryService discovery,ProfileService profiles,SafetyService safety) { this.discovery=discovery; this.profiles=profiles; this.safety=safety; }
    @GetMapping("/search") @Operation(summary="Discover active users using public profile filters")
    public PageResponse<PublicProfile> search(@AuthenticationPrincipal Jwt jwt,@RequestParam(required=false) @Size(max=100) String q,
        @RequestParam(required=false) @Size(max=100) String teachingSkill,
        @RequestParam(required=false) @Size(max=100) String learningSkill,
        @RequestParam(required=false) @Positive Long categoryId,@RequestParam(required=false) Proficiency proficiency,
        @RequestParam(required=false) @Size(max=35) String language,@RequestParam(required=false) LearningMode learningMode,
        @RequestParam(required=false) @DecimalMin("0") @DecimalMax("5") Double minRating,
        @RequestParam(defaultValue="0") @Min(0) int page,@RequestParam(defaultValue="20") @Min(1) @Max(100) int size,
        @RequestParam(defaultValue="username") String sort,@RequestParam(defaultValue="ASC") Sort.Direction direction) {
        return discovery.search(Long.parseLong(jwt.getSubject()),q,teachingSkill,learningSkill,categoryId,proficiency,language,learningMode,minRating,
            new PageParameters(page,size,sort,direction));
    }
    @GetMapping("/{userId}") @Operation(summary="Read the public profile of an active user")
    public PublicProfile profile(@AuthenticationPrincipal Jwt jwt,@PathVariable @Positive long userId) {
        safety.assertAllowed(Long.parseLong(jwt.getSubject()),userId);return profiles.publicProfile(userId);
    }
}
