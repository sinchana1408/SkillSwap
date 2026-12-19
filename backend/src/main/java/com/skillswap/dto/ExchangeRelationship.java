package com.skillswap.dto;
import com.skillswap.entity.ExchangeStatus;
public record ExchangeRelationship(Long id, Long otherUserId, Long offeredSkillId, Long requestedSkillId, ExchangeStatus status) {}

