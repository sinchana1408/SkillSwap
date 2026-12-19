package com.skillswap.controller;

import com.skillswap.dto.*;
import com.skillswap.entity.ExchangeStatus;
import com.skillswap.service.ExchangeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.net.URI;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/exchanges") @Validated @SecurityRequirement(name="bearerAuth")
public class ExchangeController {
    private final ExchangeService service;
    public ExchangeController(ExchangeService service) { this.service=service; }
    private long actor(Jwt jwt) { return Long.parseLong(jwt.getSubject()); }

    @PostMapping @Operation(summary="Request a mutual skill exchange")
    public ResponseEntity<ExchangeRequestResponse> create(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody ExchangeRequestCreate input) {
        var result=service.create(actor(jwt),input);
        return ResponseEntity.created(URI.create("/api/exchanges/"+result.id())).body(result);
    }

    @GetMapping @Operation(summary="List the current user's exchange requests")
    public PageResponse<ExchangeRequestResponse> all(@AuthenticationPrincipal Jwt jwt,
        @RequestParam(required=false) ExchangeStatus status,@RequestParam(required=false) @Size(max=100) String q,
        @RequestParam(defaultValue="0") @Min(0) int page,@RequestParam(defaultValue="20") @Min(1) @Max(100) int size,
        @RequestParam(defaultValue="createdAt") String sort,@RequestParam(defaultValue="DESC") Sort.Direction direction) {
        return service.list(actor(jwt),"all",status,q,page,size,sort,direction);
    }
    @GetMapping("/incoming") @Operation(summary="List incoming requests")
    public PageResponse<ExchangeRequestResponse> incoming(@AuthenticationPrincipal Jwt jwt,
        @RequestParam(required=false) ExchangeStatus status,@RequestParam(required=false) @Size(max=100) String q,
        @RequestParam(defaultValue="0") @Min(0) int page,@RequestParam(defaultValue="20") @Min(1) @Max(100) int size,
        @RequestParam(defaultValue="createdAt") String sort,@RequestParam(defaultValue="DESC") Sort.Direction direction) {
        return service.list(actor(jwt),"incoming",status,q,page,size,sort,direction);
    }
    @GetMapping("/outgoing") @Operation(summary="List outgoing requests")
    public PageResponse<ExchangeRequestResponse> outgoing(@AuthenticationPrincipal Jwt jwt,
        @RequestParam(required=false) ExchangeStatus status,@RequestParam(required=false) @Size(max=100) String q,
        @RequestParam(defaultValue="0") @Min(0) int page,@RequestParam(defaultValue="20") @Min(1) @Max(100) int size,
        @RequestParam(defaultValue="createdAt") String sort,@RequestParam(defaultValue="DESC") Sort.Direction direction) {
        return service.list(actor(jwt),"outgoing",status,q,page,size,sort,direction);
    }
    @GetMapping("/active") @Operation(summary="List accepted exchanges")
    public PageResponse<ExchangeRequestResponse> active(@AuthenticationPrincipal Jwt jwt,
        @RequestParam(required=false) @Size(max=100) String q,@RequestParam(defaultValue="0") @Min(0) int page,
        @RequestParam(defaultValue="20") @Min(1) @Max(100) int size,@RequestParam(defaultValue="createdAt") String sort,
        @RequestParam(defaultValue="DESC") Sort.Direction direction) {
        return service.list(actor(jwt),"active",null,q,page,size,sort,direction);
    }
    @GetMapping("/history") @Operation(summary="List terminal exchange records")
    public PageResponse<ExchangeRequestResponse> history(@AuthenticationPrincipal Jwt jwt,
        @RequestParam(required=false) ExchangeStatus status,@RequestParam(required=false) @Size(max=100) String q,
        @RequestParam(defaultValue="0") @Min(0) int page,@RequestParam(defaultValue="20") @Min(1) @Max(100) int size,
        @RequestParam(defaultValue="createdAt") String sort,@RequestParam(defaultValue="DESC") Sort.Direction direction) {
        return service.list(actor(jwt),"history",status,q,page,size,sort,direction);
    }
    @GetMapping("/statistics") @Operation(summary="Read exchange dashboard counts and recent activity")
    public ExchangeStatistics statistics(@AuthenticationPrincipal Jwt jwt) { return service.statistics(actor(jwt)); }

    @GetMapping("/relationships") @Operation(summary="Read active exchange statuses for a batch of recommendation users")
    public List<ExchangeRelationship> relationships(@AuthenticationPrincipal Jwt jwt,
        @RequestParam @NotEmpty @Size(max=100) List<@Positive Long> userIds) {
        return service.relationships(actor(jwt),userIds);
    }
    @GetMapping("/{id}") @Operation(summary="Read an exchange as a participant")
    public ExchangeRequestResponse detail(@AuthenticationPrincipal Jwt jwt,@PathVariable @Positive long id) {
        return service.detail(actor(jwt),id);
    }
    @PatchMapping("/{id}/accept") @Operation(summary="Accept a pending incoming request")
    public ExchangeRequestResponse accept(@AuthenticationPrincipal Jwt jwt,@PathVariable @Positive long id) {
        return service.change(actor(jwt),id,ExchangeStatus.ACCEPTED,null);
    }
    @PatchMapping("/{id}/reject") @Operation(summary="Reject a pending incoming request")
    public ExchangeRequestResponse reject(@AuthenticationPrincipal Jwt jwt,@PathVariable @Positive long id) {
        return service.change(actor(jwt),id,ExchangeStatus.REJECTED,null);
    }
    @PatchMapping("/{id}/cancel") @Operation(summary="Cancel a pending or accepted exchange")
    public ExchangeRequestResponse cancel(@AuthenticationPrincipal Jwt jwt,@PathVariable @Positive long id,
        @Valid @RequestBody(required=false) ExchangeCancellation input) {
        return service.change(actor(jwt),id,ExchangeStatus.CANCELLED,input==null?null:input.reason());
    }
}

