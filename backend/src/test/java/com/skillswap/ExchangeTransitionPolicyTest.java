package com.skillswap;
import com.skillswap.entity.*;
import com.skillswap.service.ExchangeTransitionPolicy;
import com.skillswap.exception.ResourceConflictException;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ExchangeTransitionPolicyTest {
    private final ExchangeTransitionPolicy policy=new ExchangeTransitionPolicy();
    private ExchangeRequest request(ExchangeStatus status) {
        User a=mock(User.class),b=mock(User.class);
        when(a.getId()).thenReturn(1L); when(b.getId()).thenReturn(2L);
        ExchangeRequest e=mock(ExchangeRequest.class);
        when(e.getSender()).thenReturn(a); when(e.getReceiver()).thenReturn(b); when(e.getStatus()).thenReturn(status);
        return e;
    }
    @Test void enforcesRolesAndAllowedTransitions() {
        var pending=request(ExchangeStatus.PENDING);
        assertDoesNotThrow(()->policy.check(pending,2,ExchangeStatus.ACCEPTED));
        assertDoesNotThrow(()->policy.check(pending,2,ExchangeStatus.REJECTED));
        assertDoesNotThrow(()->policy.check(pending,1,ExchangeStatus.CANCELLED));
        assertThrows(AccessDeniedException.class,()->policy.check(pending,1,ExchangeStatus.ACCEPTED));
        assertThrows(AccessDeniedException.class,()->policy.check(pending,1,ExchangeStatus.REJECTED));
        assertThrows(AccessDeniedException.class,()->policy.check(pending,2,ExchangeStatus.CANCELLED));
        assertThrows(EntityNotFoundException.class,()->policy.check(pending,3,ExchangeStatus.ACCEPTED));
        var accepted=request(ExchangeStatus.ACCEPTED);
        assertDoesNotThrow(()->policy.check(accepted,1,ExchangeStatus.CANCELLED));
        assertDoesNotThrow(()->policy.check(accepted,2,ExchangeStatus.CANCELLED));
        assertThrows(ResourceConflictException.class,()->policy.check(accepted,2,ExchangeStatus.COMPLETED));
        for(var terminal:new ExchangeStatus[]{ExchangeStatus.REJECTED,ExchangeStatus.CANCELLED,ExchangeStatus.COMPLETED})
            assertThrows(ResourceConflictException.class,()->policy.check(request(terminal),2,ExchangeStatus.ACCEPTED));
    }
}

