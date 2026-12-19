package com.skillswap.dto;
import jakarta.validation.constraints.*;
public record ExchangeRequestCreate(@NotNull @Positive Long receiverId, @NotNull @Positive Long offeredSkillId,
    @NotNull @Positive Long requestedSkillId, @Size(max=1000) String introduction) {}

