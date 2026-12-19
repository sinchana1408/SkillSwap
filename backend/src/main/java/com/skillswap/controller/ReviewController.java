package com.skillswap.controller;
import com.skillswap.dto.*;
import com.skillswap.service.ReviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.net.URI;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api") @Validated @SecurityRequirement(name="bearerAuth")
public class ReviewController {
    private final ReviewService service;
    public ReviewController(ReviewService s){service=s;}
    private long actor(Jwt j){return Long.parseLong(j.getSubject());}
    @PostMapping("/reviews") @Operation(summary="Review a completed session")
    public ResponseEntity<ReviewView> submit(@AuthenticationPrincipal Jwt j,@Valid @RequestBody ReviewRequest r){
        var v=service.submit(actor(j),r);return ResponseEntity.created(URI.create("/api/reviews/"+v.id())).body(v);}
    @PutMapping("/reviews/{id}") @Operation(summary="Edit an owned review within the edit window")
    public ReviewView edit(@AuthenticationPrincipal Jwt j,@PathVariable @Positive long id,@Valid @RequestBody ReviewRequest r){return service.edit(actor(j),id,r);}
    @DeleteMapping("/reviews/{id}") @Operation(summary="Withdraw an owned review")
    public ResponseEntity<Void> withdraw(@AuthenticationPrincipal Jwt j,@PathVariable @Positive long id){service.withdraw(actor(j),id);return ResponseEntity.noContent().build();}
    @GetMapping("/reviews/eligible-sessions") @Operation(summary="List sessions awaiting your review")
    public PageResponse<EligibleReview> eligible(@AuthenticationPrincipal Jwt j,@RequestParam(defaultValue="0") @Min(0) int page,
        @RequestParam(defaultValue="20") @Min(1) @Max(100) int size){return service.eligibleSessions(actor(j),page,size);}
    @GetMapping("/reviews/me/submitted") @Operation(summary="List your submitted reviews")
    public PageResponse<ReviewView> submitted(@AuthenticationPrincipal Jwt j,@RequestParam(defaultValue="0") @Min(0) int page,
        @RequestParam(defaultValue="20") @Min(1) @Max(100) int size,@RequestParam(defaultValue="createdAt") String sort,
        @RequestParam(defaultValue="DESC") Sort.Direction direction,@RequestParam(required=false) @Min(1) @Max(5) Integer rating,
        @RequestParam(required=false) @Positive Long skillId){return service.submitted(actor(j),rating,skillId,page,size,sort,direction);}
    @GetMapping("/reviews/me/received") @Operation(summary="List reviews received by you")
    public PageResponse<ReviewView> received(@AuthenticationPrincipal Jwt j,@RequestParam(defaultValue="0") @Min(0) int page,
        @RequestParam(defaultValue="20") @Min(1) @Max(100) int size,@RequestParam(defaultValue="createdAt") String sort,
        @RequestParam(defaultValue="DESC") Sort.Direction direction,@RequestParam(required=false) @Min(1) @Max(5) Integer rating,
        @RequestParam(required=false) @Positive Long skillId){return service.received(actor(j),rating,skillId,page,size,sort,direction);}
    @GetMapping("/users/{id}/reviews") @Operation(summary="List published structured reviews")
    public PageResponse<PublicReviewView> published(@AuthenticationPrincipal Jwt j,@PathVariable @Positive long id,
        @RequestParam(required=false) @Min(1) @Max(5) Integer rating,@RequestParam(required=false) @Positive Long skillId,
        @RequestParam(defaultValue="0") @Min(0) int page,@RequestParam(defaultValue="20") @Min(1) @Max(100) int size,
        @RequestParam(defaultValue="createdAt") String sort,@RequestParam(defaultValue="DESC") Sort.Direction direction){
        return service.published(actor(j),id,rating,skillId,page,size,sort,direction);}
    @GetMapping("/users/{id}/rating-summary") @Operation(summary="Read eligible rating aggregates")
    public RatingSummary summary(@AuthenticationPrincipal Jwt j,@PathVariable @Positive long id){return service.summary(actor(j),id);}
}
