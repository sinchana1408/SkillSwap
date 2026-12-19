package com.skillswap;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillswap.config.SecuritySettings;
import com.skillswap.security.AuthRateLimitFilter;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ExchangeRateLimitTest {
    @Test void exchangeMutationsShareABucketAndReadsRemainAvailable() throws Exception {
        var settings=new SecuritySettings("issuer","audience",60,600,false,"",30);
        var filter=new AuthRateLimitFilter(settings,new ObjectMapper(),2,3);
        FilterChain chain=mock(FilterChain.class);
        for(String[] route:new String[][]{{"POST","/api/exchanges"},{"PATCH","/api/exchanges/42/accept"}}) {
            var request=new MockHttpServletRequest(route[0],route[1]);
            request.setRemoteAddr("192.0.2.1");
            var response=new MockHttpServletResponse();
            filter.doFilter(request,response,chain);
            assertEquals(200,response.getStatus());
        }
        var request=new MockHttpServletRequest("PATCH","/api/exchanges/99/cancel");
        request.setRemoteAddr("192.0.2.1");
        var blocked=new MockHttpServletResponse();
        filter.doFilter(request,blocked,chain);
        assertEquals(429,blocked.getStatus());
        assertTrue(Integer.parseInt(blocked.getHeader("Retry-After"))>=1);
        assertTrue(Integer.parseInt(blocked.getHeader("Retry-After"))<=60);
        var read=new MockHttpServletRequest("GET","/api/exchanges");
        read.setRemoteAddr("192.0.2.1");
        filter.doFilter(read,new MockHttpServletResponse(),chain);
        verify(chain,times(3)).doFilter(any(),any());
    }
    @Test void expensiveReadsShareABucketAndReturnRetryInformation() throws Exception {
        var settings=new SecuritySettings("issuer","audience",60,600,false,"",30);
        var filter=new AuthRateLimitFilter(settings,new ObjectMapper(),2,2);
        var chain=mock(FilterChain.class);
        for(String path:new String[]{"/api/matches","/api/users/search"}) {
            var req=new MockHttpServletRequest("GET",path);req.setRemoteAddr("192.0.2.2");
            var res=new MockHttpServletResponse();filter.doFilter(req,res,chain);assertEquals(200,res.getStatus());
        }
        var req=new MockHttpServletRequest("GET","/api/admin/dashboard");req.setRemoteAddr("192.0.2.2");
        var res=new MockHttpServletResponse();filter.doFilter(req,res,chain);
        assertEquals(429,res.getStatus());assertNotNull(res.getHeader("Retry-After"));
        assertTrue(res.getContentAsString().contains("retryAfterSeconds"));
    }
}
