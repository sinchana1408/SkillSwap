package com.skillswap.controller;

import com.skillswap.dto.*;
import com.skillswap.entity.SessionStatus;
import com.skillswap.scheduling.SessionTransitionPolicy.Action;
import com.skillswap.service.SessionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.net.URI;
import java.time.Instant;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api") @Validated @SecurityRequirement(name="bearerAuth")
public class SessionController {
    private final SessionService service;
    public SessionController(SessionService service) { this.service=service; }
    private long actor(Jwt jwt) { return Long.parseLong(jwt.getSubject()); }

    @PostMapping("/sessions") @Operation(summary="Propose an online learning session")
    public ResponseEntity<SessionView> propose(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody SessionProposalRequest input,
        @RequestHeader(name="Idempotency-Key",required=false) String key) {
        SessionView result=service.propose(actor(jwt),input,key);
        return ResponseEntity.created(URI.create("/api/sessions/"+result.id())).body(result);
    }
    @GetMapping("/sessions") @Operation(summary="List participant sessions")
    public PageResponse<SessionView> list(@AuthenticationPrincipal Jwt jwt,@RequestParam(required=false) SessionStatus status,
        @RequestParam(required=false) @Positive Long exchangeId,@RequestParam(required=false) Instant from,
        @RequestParam(required=false) Instant to,@RequestParam(defaultValue="0") @Min(0) int page,
        @RequestParam(defaultValue="20") @Min(1) @Max(100) int size,@RequestParam(defaultValue="startsAt") String sort,
        @RequestParam(defaultValue="DESC") Sort.Direction direction) {
        return service.list(actor(jwt),"all",status,exchangeId,from,to,page,size,sort,direction);
    }
    @GetMapping("/sessions/upcoming") @Operation(summary="List upcoming confirmed schedules")
    public PageResponse<SessionView> upcoming(@AuthenticationPrincipal Jwt jwt,@RequestParam(required=false) @Positive Long exchangeId,
        @RequestParam(required=false) Instant from,@RequestParam(required=false) Instant to,
        @RequestParam(defaultValue="0") @Min(0) int page,@RequestParam(defaultValue="20") @Min(1) @Max(100) int size,
        @RequestParam(defaultValue="startsAt") String sort,@RequestParam(defaultValue="ASC") Sort.Direction direction) {
        return service.list(actor(jwt),"upcoming",null,exchangeId,from,to,page,size,sort,direction);
    }
    @GetMapping("/sessions/history") @Operation(summary="List terminal sessions")
    public PageResponse<SessionView> history(@AuthenticationPrincipal Jwt jwt,@RequestParam(required=false) SessionStatus status,
        @RequestParam(required=false) @Positive Long exchangeId,@RequestParam(required=false) Instant from,
        @RequestParam(required=false) Instant to,@RequestParam(defaultValue="0") @Min(0) int page,
        @RequestParam(defaultValue="20") @Min(1) @Max(100) int size,@RequestParam(defaultValue="startsAt") String sort,
        @RequestParam(defaultValue="DESC") Sort.Direction direction) {
        return service.list(actor(jwt),"history",status,exchangeId,from,to,page,size,sort,direction);
    }
    @GetMapping("/sessions/statistics") @Operation(summary="Read session dashboard statistics")
    public SessionStatistics statistics(@AuthenticationPrincipal Jwt jwt) { return service.statistics(actor(jwt)); }
    @GetMapping("/sessions/{id}") @Operation(summary="Read a participant session")
    public SessionView detail(@AuthenticationPrincipal Jwt jwt,@PathVariable @Positive long id) { return service.detail(actor(jwt),id); }

    @GetMapping("/exchanges/{id}/sessions") @Operation(summary="List sessions for an exchange")
    public PageResponse<SessionView> exchange(@AuthenticationPrincipal Jwt jwt,@PathVariable @Positive long id,
        @RequestParam(defaultValue="0") @Min(0) int page,@RequestParam(defaultValue="20") @Min(1) @Max(100) int size) {
        return service.exchangeSessions(actor(jwt),id,page,size);
    }
    @GetMapping("/exchanges/{id}/available-slots") @Operation(summary="Find shared available slots",
        description="Returns only shared slots. Unknown availability requires explicit acknowledgement when proposing and confirming.")
    public AvailableSlots slots(@AuthenticationPrincipal Jwt jwt,@PathVariable @Positive long id,
        @RequestParam(defaultValue="60") @Positive int durationMinutes,@RequestParam(required=false) @Size(max=64) String timezone,
        @RequestParam(required=false) @Positive Long excludeSessionId) {
        return service.slots(actor(jwt),id,durationMinutes,timezone,excludeSessionId);
    }
    @PatchMapping("/sessions/{id}/confirm") @Operation(summary="Confirm a proposal or replacement time")
    public SessionView confirm(@AuthenticationPrincipal Jwt jwt,@PathVariable @Positive long id,
        @Valid @RequestBody(required=false) SessionDecisionRequest input) {
        return service.decide(actor(jwt),id,Action.CONFIRM,input);
    }
    @PatchMapping("/sessions/{id}/decline") @Operation(summary="Decline a proposal or replacement time")
    public SessionView decline(@AuthenticationPrincipal Jwt jwt,@PathVariable @Positive long id) {
        return service.decide(actor(jwt),id,Action.DECLINE,null);
    }
    @PatchMapping("/sessions/{id}/cancel") @Operation(summary="Cancel a session or withdraw a replacement")
    public SessionView cancel(@AuthenticationPrincipal Jwt jwt,@PathVariable @Positive long id,
        @Valid @RequestBody(required=false) SessionDecisionRequest input) { return service.decide(actor(jwt),id,Action.CANCEL,input); }
    @PatchMapping("/sessions/{id}/reschedule") @Operation(summary="Propose a replacement time for a confirmed session")
    public SessionView reschedule(@AuthenticationPrincipal Jwt jwt,@PathVariable @Positive long id,@Valid @RequestBody SessionTimeRequest input) {
        return service.reschedule(actor(jwt),id,input);
    }
    @PatchMapping("/sessions/{id}/complete") @Operation(summary="Confirm session completion after its end")
    public SessionView complete(@AuthenticationPrincipal Jwt jwt,@PathVariable @Positive long id) {
        return service.decide(actor(jwt),id,Action.COMPLETE,null);
    }
    @PatchMapping("/exchanges/{id}/complete") @Operation(summary="Confirm exchange completion")
    public ExchangeRequestResponse completeExchange(@AuthenticationPrincipal Jwt jwt,@PathVariable @Positive long id) {
        return service.completeExchange(actor(jwt),id);
    }
}

