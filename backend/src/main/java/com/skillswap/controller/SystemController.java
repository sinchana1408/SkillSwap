package com.skillswap.controller;

import com.skillswap.dto.SystemStatus;
import com.skillswap.service.SystemStatusService;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/system")
public class SystemController {
    private final SystemStatusService service;

    public SystemController(SystemStatusService service) {
        this.service = service;
    }

    @Operation(summary = "Check the application status")
    @GetMapping("/status")
    public SystemStatus status() {
        return service.getStatus();
    }
}
