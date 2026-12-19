package com.skillswap.dto;
import java.util.List;
public record SessionStatistics(long upcomingConfirmed,long pendingProposals,long completed,SessionView next,
    List<SessionView> recent) {}

