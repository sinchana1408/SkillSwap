package com.skillswap.dto;
import java.math.BigDecimal;
public record MatchWeightDTO(BigDecimal forward,BigDecimal reverse,BigDecimal availability,
                             BigDecimal proficiency,BigDecimal quality) {}
