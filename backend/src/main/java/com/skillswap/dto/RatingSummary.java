package com.skillswap.dto;
public record RatingSummary(Double averageOverall,long total,long five,long four,long three,long two,long one,
    Double averageKnowledge,Double averageCommunication,Double averagePunctuality,Double averageTeaching,long completedSessions) {}
