package com.skillswap.security;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Set;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.csrf.*;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.web.filter.OncePerRequestFilter;

/** Require the existing CSRF cookie/header pair for administrative mutations, including bearer requests. */
public final class AdminCsrfFilter extends OncePerRequestFilter {
    private static final Set<String> SAFE=Set.of("GET","HEAD","OPTIONS","TRACE");
    private final CsrfTokenRepository tokens; private final AccessDeniedHandler denied;
    public AdminCsrfFilter(CsrfTokenRepository tokens,AccessDeniedHandler denied){this.tokens=tokens;this.denied=denied;}
    @Override protected boolean shouldNotFilter(HttpServletRequest request){
        return SAFE.contains(request.getMethod()) ||
            !request.getRequestURI().substring(request.getContextPath().length()).startsWith("/api/admin/");
    }
    @Override protected void doFilterInternal(HttpServletRequest request,HttpServletResponse response,FilterChain chain)
            throws ServletException,IOException {
        CsrfToken token=tokens.loadToken(request);
        String provided=token==null?null:request.getHeader(token.getHeaderName());
        if(provided==null || !MessageDigest.isEqual(token.getToken().getBytes(StandardCharsets.UTF_8),provided.getBytes(StandardCharsets.UTF_8))){
            denied.handle(request,response,new AccessDeniedException("A valid CSRF token is required."));return;
        }
        chain.doFilter(request,response);
    }
}

