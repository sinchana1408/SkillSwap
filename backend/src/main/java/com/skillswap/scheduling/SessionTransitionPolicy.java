package com.skillswap.scheduling;
import com.skillswap.entity.SessionStatus;
import com.skillswap.exception.ResourceConflictException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

@Component
public class SessionTransitionPolicy {
    public enum Action { CONFIRM, DECLINE, CANCEL, RESCHEDULE, COMPLETE }
    public void check(Action action,SessionStatus status,long actor,long proposer,boolean replacement) {
        boolean valid=switch(action) {
            case CONFIRM, DECLINE -> status==SessionStatus.PROPOSED;
            case CANCEL -> status==SessionStatus.PROPOSED || status==SessionStatus.CONFIRMED;
            case RESCHEDULE -> status==SessionStatus.CONFIRMED;
            case COMPLETE -> status==SessionStatus.CONFIRMED || status==SessionStatus.COMPLETED;
        };
        if(!valid) throw new ResourceConflictException("This action is not allowed for the current session status.");
        if((action==Action.CONFIRM || action==Action.DECLINE) && actor==proposer)
            throw new AccessDeniedException("Only the other participant can decide this proposal.");
        if(action==Action.CANCEL && status==SessionStatus.PROPOSED && !replacement && actor!=proposer)
            throw new AccessDeniedException("Only the proposer can cancel a pending proposal.");
    }
}

