package com.skillswap.dto;

import com.skillswap.entity.*;
import jakarta.validation.constraints.*;
import java.time.Instant;

public record CategoryResponse(Long id, String name, Instant createdAt, Instant updatedAt) {}

