package com.skillswap.controller;
import com.skillswap.dto.*;
import com.skillswap.service.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api") @Validated @SecurityRequirement(name="bearerAuth")
public class SafetyController {
    private final SafetyService safety; private final NotificationPreferencesService preferences;
    public SafetyController(SafetyService s,NotificationPreferencesService p){safety=s;preferences=p;}
    private long actor(Jwt j){return Long.parseLong(j.getSubject());}
    @GetMapping("/users/me/blocked-users") @Operation(summary="List users you have blocked")
    public List<ExchangeParticipant> blocked(@AuthenticationPrincipal Jwt j){return safety.blocked(actor(j));}
    @PostMapping("/users/{id}/block") @Operation(summary="Block another user")
    public ResponseEntity<Void> block(@AuthenticationPrincipal Jwt j,@PathVariable @Positive long id){safety.block(actor(j),id);return ResponseEntity.noContent().build();}
    @DeleteMapping("/users/{id}/block") @Operation(summary="Remove your block")
    public ResponseEntity<Void> unblock(@AuthenticationPrincipal Jwt j,@PathVariable @Positive long id){safety.unblock(actor(j),id);return ResponseEntity.noContent().build();}
    @PostMapping("/reports") @Operation(summary="Submit a confidential structured safety report")
    public ResponseEntity<Void> report(@AuthenticationPrincipal Jwt j,@Valid @RequestBody SafetyReportRequest r){safety.report(actor(j),r);return ResponseEntity.accepted().build();}
    @GetMapping("/users/me/notification-preferences") @Operation(summary="Read your notification preferences")
    public NotificationPreferencesRequest preferences(@AuthenticationPrincipal Jwt j){return preferences.values(actor(j));}
    @PutMapping("/users/me/notification-preferences") @Operation(summary="Update your notification preferences")
    public NotificationPreferencesRequest update(@AuthenticationPrincipal Jwt j,@Valid @RequestBody NotificationPreferencesRequest r){
        return preferences.update(actor(j),r);}
}
