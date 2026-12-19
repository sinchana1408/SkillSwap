package com.skillswap.dto;
/** Components are normalized to 0..1; weights describe the active configuration. */
public record MatchScoreBreakdownDTO(double forward,double reverse,double availability,double proficiency,double quality,
                                     MatchWeightDTO weights) {}
