package com.skillswap.dto;

import java.time.Instant;

public record UserProfileResponse(Long id, String displayName, String bio, String timezone,
                                  Instant createdAt, Instant updatedAt) {}
