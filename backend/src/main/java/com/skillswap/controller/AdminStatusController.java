package com.skillswap.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin")
@SecurityRequirement(name = "bearerAuth")
public class AdminStatusController {
    @GetMapping("/status") @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Check administrator authorization")
    public Map<String, String> status() { return Map.of("status", "UP"); }
}

