package com.skillswap.dto;
import jakarta.validation.constraints.Size;
public record SessionDecisionRequest(boolean acknowledgeUnknownAvailability,@Size(max=500) String reason) {}

