package com.skillswap.controller;
import com.skillswap.dto.*;
import com.skillswap.entity.SkillType;
import com.skillswap.service.SkillManagementService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/users/me/skills") @SecurityRequirement(name="bearerAuth")
public class SkillAssignmentController {
    private final SkillManagementService service;
    public SkillAssignmentController(SkillManagementService service) { this.service=service; }
    private long id(Jwt jwt) { return Long.parseLong(jwt.getSubject()); }
    @GetMapping @Operation(summary="List own teaching and learning skills")
    public List<SkillView> list(@AuthenticationPrincipal Jwt jwt,@RequestParam(required=false) SkillType type) {
        return service.mine(id(jwt),type);
    }
    @PostMapping @Operation(summary="Assign an active catalog skill to the current user")
    public ResponseEntity<SkillView> add(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody SkillAssignment req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.add(id(jwt),req));
    }
    @PutMapping("/{id}") @Operation(summary="Edit own skill details")
    public SkillView edit(@AuthenticationPrincipal Jwt jwt,@PathVariable String id,@Valid @RequestBody SkillAssignment req) {
        return service.edit(id(jwt),id,req);
    }
    @DeleteMapping("/{id}") @Operation(summary="Remove own skill assignment")
    public ResponseEntity<Void> remove(@AuthenticationPrincipal Jwt jwt,@PathVariable String id) {
        service.remove(id(jwt),id); return ResponseEntity.noContent().build();
    }
}
