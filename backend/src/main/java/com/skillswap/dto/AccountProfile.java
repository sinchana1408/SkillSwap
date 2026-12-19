package com.skillswap.dto;

import jakarta.validation.constraints.*;
import com.skillswap.security.StrongPassword;
import java.time.Instant;
import java.util.List;

public record AccountProfile(Long id, String fullName, String username, String email, String bio, String timezone, List<String> roles) {}

