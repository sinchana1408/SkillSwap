package com.skillswap.dto;
import jakarta.validation.constraints.Size;
public record ExchangeCancellation(@Size(max=500) String reason) {}

