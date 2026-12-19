package com.skillswap.controller;
import com.skillswap.dto.*;
import com.skillswap.service.ExchangeNotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.constraints.*;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/notifications") @Validated @SecurityRequirement(name="bearerAuth")
public class ExchangeNotificationController {
    private final ExchangeNotificationService service;
    public ExchangeNotificationController(ExchangeNotificationService s){service=s;}
    private long actor(Jwt j){return Long.parseLong(j.getSubject());}
    @GetMapping @Operation(summary="List own notifications, newest first")
    public PageResponse<NotificationResponse> mine(@AuthenticationPrincipal Jwt j,
        @RequestParam(defaultValue="0") @Min(0) int page,@RequestParam(defaultValue="20") @Min(1) @Max(100) int size,
        @RequestParam(required=false) @Size(max=40) String type,@RequestParam(required=false) Boolean read){
        return service.mine(actor(j),page,size,type,read);
    }
    @GetMapping("/unread-count") @Operation(summary="Count unread notifications")
    public java.util.Map<String,Long> unread(@AuthenticationPrincipal Jwt j){return java.util.Map.of("count",service.unread(actor(j)));}
    @GetMapping("/{id}") @Operation(summary="Read an owned notification")
    public NotificationResponse detail(@AuthenticationPrincipal Jwt j,@PathVariable @Positive long id){return service.detail(actor(j),id);}
    @PatchMapping("/{id}/read") @Operation(summary="Mark an owned notification read")
    public NotificationResponse read(@AuthenticationPrincipal Jwt j,@PathVariable @Positive long id){return service.read(actor(j),id);}
    @PatchMapping("/read-all") @Operation(summary="Mark all own notifications read")
    public ResponseEntity<Void> all(@AuthenticationPrincipal Jwt j){service.readAll(actor(j));return ResponseEntity.noContent().build();}
    @DeleteMapping("/{id}") @Operation(summary="Dismiss an owned notification")
    public ResponseEntity<Void> dismiss(@AuthenticationPrincipal Jwt j,@PathVariable @Positive long id){service.dismiss(actor(j),id);return ResponseEntity.noContent().build();}
}
