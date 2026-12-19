package com.skillswap.service;

import com.skillswap.entity.*;
import com.skillswap.exception.ResourceConflictException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

@Component
public class ExchangeTransitionPolicy {
    public void check(ExchangeRequest request, long actor, ExchangeStatus next) {
        long sender=request.getSender().getId(), receiver=request.getReceiver().getId();
        if(actor!=sender && actor!=receiver) throw new jakarta.persistence.EntityNotFoundException();
        ExchangeStatus current=request.getStatus();
        boolean allowed=switch(next) {
            case ACCEPTED, REJECTED -> current==ExchangeStatus.PENDING && actor==receiver;
            case CANCELLED -> current==ExchangeStatus.PENDING && actor==sender || current==ExchangeStatus.ACCEPTED;
            default -> false;
        };
        if(allowed) return;
        if(current==ExchangeStatus.PENDING && ((next==ExchangeStatus.ACCEPTED || next==ExchangeStatus.REJECTED) && actor!=receiver
            || next==ExchangeStatus.CANCELLED && actor!=sender))
            throw new AccessDeniedException("This action is not permitted.");
        throw new ResourceConflictException("This transition is not allowed for the current exchange status.");
    }
}

