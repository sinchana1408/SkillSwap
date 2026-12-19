package com.skillswap.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillswap.config.SecuritySettings;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Set;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.beans.factory.annotation.Value;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Component
public class AuthRateLimitFilter extends OncePerRequestFilter {
    private static final Logger log=LoggerFactory.getLogger(AuthRateLimitFilter.class);
    private static final Set<String> PATHS = Set.of("/api/auth/register", "/api/auth/login", "/api/auth/refresh", "/api/users/me/password");
    private record Bucket(long window, int count) {}
    private final LinkedHashMap<String, Bucket> buckets = new LinkedHashMap<>(256, .75f, true) {
        @Override protected boolean removeEldestEntry(java.util.Map.Entry<String, Bucket> eldest) { return size() > 10000; }
    };
    private final SecuritySettings settings;
    private final ObjectMapper json;
    private final int exchangeLimit;
    private final int readLimit;
    public AuthRateLimitFilter(SecuritySettings settings, ObjectMapper json,
            @Value("${app.security.exchange-requests-per-minute:60}") int exchangeLimit,
            @Value("${app.security.read-requests-per-minute:300}") int readLimit) {
        if (exchangeLimit < 1 || readLimit < 1) throw new IllegalArgumentException("Invalid rate limit");
        this.settings = settings; this.json = json; this.exchangeLimit = exchangeLimit; this.readLimit=readLimit;
    }
    private boolean expensiveRead(HttpServletRequest r) {
        String path=r.getRequestURI();
        return "GET".equals(r.getMethod()) && (path.equals("/api/matches") || path.matches("/api/matches/[0-9]+") ||
            path.equals("/api/users/search") || path.equals("/api/admin/dashboard") || path.startsWith("/api/admin/analytics/"));
    }
    private boolean exchangeMutation(HttpServletRequest r) {
        return ("POST".equals(r.getMethod()) && "/api/exchanges".equals(r.getRequestURI()))
            || ("PATCH".equals(r.getMethod()) && r.getRequestURI().matches("/api/exchanges/[0-9]+/(accept|reject|cancel|complete)"))
            || ("POST".equals(r.getMethod()) && "/api/sessions".equals(r.getRequestURI()))
            || ("PATCH".equals(r.getMethod()) && r.getRequestURI().matches("/api/sessions/[0-9]+/(confirm|decline|cancel|reschedule|complete)"));
    }
    private boolean safetyMutation(HttpServletRequest r) {
        String path=r.getRequestURI(), method=r.getMethod();
        return (path.startsWith("/api/admin/") && Set.of("POST","PUT","PATCH","DELETE").contains(method)) ||
            ("POST".equals(method) && (path.equals("/api/reports") || path.equals("/api/reviews") ||
            path.equals("/api/admin/announcements") || path.matches("/api/users/[0-9]+/block")))
            || ("PUT".equals(method) && (path.matches("/api/reviews/[0-9]+") || path.equals("/api/users/me/notification-preferences")))
            || ("DELETE".equals(method) && (path.matches("/api/reviews/[0-9]+") || path.matches("/api/users/[0-9]+/block")
                || path.matches("/api/notifications/[0-9]+")))
            || ("PATCH".equals(method) && (path.matches("/api/notifications/[0-9]+/read") || path.equals("/api/notifications/read-all")));
    }
    @Override protected boolean shouldNotFilter(HttpServletRequest r) {
        return !exchangeMutation(r) && !safetyMutation(r) && !expensiveRead(r) && (!( "POST".equals(r.getMethod()) || "PUT".equals(r.getMethod())) || !PATHS.contains(r.getRequestURI()));
    }
    @Override protected void doFilterInternal(HttpServletRequest r, HttpServletResponse s, FilterChain chain) throws ServletException, IOException {
        long window = System.currentTimeMillis() / 60000;
        boolean allowed, firstRejection;
        synchronized (buckets) {
            boolean exchange = exchangeMutation(r);
            boolean safety=safetyMutation(r);
            boolean read=expensiveRead(r);
            String key = r.getRemoteAddr() + ":" + (exchange ? "exchange-mutations" : safety?"safety-mutations":read?"expensive-reads":r.getRequestURI());
            Bucket old = buckets.get(key);
            int count = old == null || old.window != window ? 1 : old.count + 1;
            buckets.put(key, new Bucket(window, count));
            int limit=exchange || safety ? exchangeLimit : read?readLimit:settings.requestsPerMinute;
            allowed = count <= limit;
            firstRejection = count == limit + 1;
        }
        if (!allowed) {
            if(firstRejection) log.atInfo().addKeyValue("event","rate_limit_exceeded")
                .addKeyValue("traceId",org.slf4j.MDC.get("traceId")).log("Request rate limit exceeded");
            int retry=60-(int)(System.currentTimeMillis()/1000%60);
            s.setStatus(429); s.setHeader("Retry-After", Integer.toString(retry)); s.setHeader("Cache-Control","no-store");
            s.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
            var problem=ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS, "Too many requests.");
            problem.setProperty("retryAfterSeconds",retry);json.writeValue(s.getOutputStream(),problem);
            return;
        }
        chain.doFilter(r, s);
    }
}

