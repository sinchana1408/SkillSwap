package com.skillswap.dto;
import java.util.List;
public record ExchangeStatistics(long incomingPending, long outgoingPending, long active, List<ExchangeRequestResponse> recent) {}

