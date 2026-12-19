package com.skillswap.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerMapping;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestCorrelationFilter extends OncePerRequestFilter {
    private static final Logger log=LoggerFactory.getLogger(RequestCorrelationFilter.class);
    @Override protected void doFilterInternal(HttpServletRequest request,HttpServletResponse response,FilterChain chain)
            throws ServletException,IOException {
        String id=UUID.randomUUID().toString();
        response.setHeader("X-Correlation-ID",id);
        long start=System.nanoTime();
        try(var ignored=MDC.putCloseable("traceId",id)) {
            try {chain.doFilter(request,response);}
            finally {
                long ms=(System.nanoTime()-start)/1_000_000;
                if(response.getStatus()>=500 || ms>=1000) {
                    Object pattern=request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
                    log.atWarn().addKeyValue("event","request_slow_or_failed").addKeyValue("traceId",id)
                        .addKeyValue("method",request.getMethod()).addKeyValue("route",pattern==null?"unmapped":pattern)
                        .addKeyValue("status",response.getStatus()).addKeyValue("durationMs",ms).log("Request completed");
                }
            }
        }
    }
}
