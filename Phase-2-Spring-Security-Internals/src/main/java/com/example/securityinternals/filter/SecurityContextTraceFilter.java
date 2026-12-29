package com.example.securityinternals.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Educational filter. Does not authenticate users or make authorization decisions.
 * Never logs passwords, tokens, headers, cookies, or request bodies.
 */
public class SecurityContextTraceFilter extends OncePerRequestFilter {
    private static final Logger log = LoggerFactory.getLogger(SecurityContextTraceFilter.class);

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        boolean loggedIn = auth != null && auth.isAuthenticated()
                && !(auth instanceof AnonymousAuthenticationToken);
        log.info("[Security context before authorization] method={}, loggedIn={}, authenticationType={}",
                request.getMethod(), loggedIn, auth == null ? "none" : auth.getClass().getSimpleName());
        try {
            filterChain.doFilter(request, response);
        } finally {
            log.info("[Security filter exit] status={}", response.getStatus());
        }
    }
}
