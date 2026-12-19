package com.skillswap;

import com.skillswap.exception.ApiExceptionHandler;
import com.skillswap.security.RequestCorrelationFilter;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class Phase11SecurityTest {
    @Test void correlationIdsAreGeneratedAndScopedToTheRequest() throws Exception {
        var filter=new RequestCorrelationFilter();
        var request=new MockHttpServletRequest("GET","/api/users/search");
        request.addHeader("X-Correlation-ID","untrusted-input");
        var response=new MockHttpServletResponse();
        filter.doFilter(request,response,(req,res)->{
            assertNotNull(MDC.get("traceId"));
            assertEquals(response.getHeader("X-Correlation-ID"),MDC.get("traceId"));
        });
        assertDoesNotThrow(()->UUID.fromString(response.getHeader("X-Correlation-ID")));
        assertNotEquals("untrusted-input",response.getHeader("X-Correlation-ID"));
        assertNull(MDC.get("traceId"));
    }

    @Test void unexpectedErrorsDoNotExposeExceptionDetails() {
        var problem=new ApiExceptionHandler().unexpected(new IllegalStateException("private diagnostic"));
        assertEquals(500,problem.getStatus());
        assertEquals("An unexpected error occurred.",problem.getDetail());
    }
}
