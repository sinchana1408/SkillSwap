package com.skillswap.controller;
import com.skillswap.dto.*;
import com.skillswap.service.AvailabilityService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/users/me/availability") @SecurityRequirement(name="bearerAuth")
public class AvailabilityController {
    private final AvailabilityService service;
    public AvailabilityController(AvailabilityService service) { this.service=service; }
    private long id(Jwt jwt) { return Long.parseLong(jwt.getSubject()); }
    @GetMapping @Operation(summary="List own weekly intervals in the profile timezone")
    public List<AvailabilityView> list(@AuthenticationPrincipal Jwt jwt) { return service.mine(id(jwt)); }
    @PostMapping @Operation(summary="Add a non-overlapping weekly interval")
    public ResponseEntity<AvailabilityView> add(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody AvailabilityRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.add(id(jwt),req));
    }
    @PutMapping("/{interval}") @Operation(summary="Update own weekly interval")
    public AvailabilityView edit(@AuthenticationPrincipal Jwt jwt,@PathVariable long interval,@Valid @RequestBody AvailabilityRequest req) {
        return service.edit(id(jwt),interval,req);
    }
    @DeleteMapping("/{interval}") @Operation(summary="Remove own weekly interval")
    public ResponseEntity<Void> remove(@AuthenticationPrincipal Jwt jwt,@PathVariable long interval) {
        service.remove(id(jwt),interval); return ResponseEntity.noContent().build();
    }
}
