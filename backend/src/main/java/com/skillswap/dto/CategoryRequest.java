package com.skillswap.dto;

import com.skillswap.entity.*;
import jakarta.validation.constraints.*;
import java.time.Instant;

public record CategoryRequest(@NotBlank @Size(max = 100) String name) {}

