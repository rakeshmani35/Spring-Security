package com.example.securityinternals.controller;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class SecurityController {
    @GetMapping("/api/public")
    public Map<String, String> publicApi() {
        return Map.of("message", "Public endpoint: no login required");
    }

    @GetMapping({"/", "/api/secure"})
    @SecurityRequirement(name = "basicAuth")
    public Map<String, String> secureApi(Authentication authentication) {
        return Map.of("message", "Authenticated successfully",
                "username", authentication.getName());
    }

    @GetMapping("/api/me")
    @SecurityRequirement(name = "basicAuth")
    public Map<String, Object> currentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return Map.of(
                "username", auth.getName(),
                "authenticated", auth.isAuthenticated(),
                "authenticationType", auth.getClass().getSimpleName(),
                "principalType", auth.getPrincipal().getClass().getSimpleName(),
                "authorities", auth.getAuthorities().stream().map(GrantedAuthority::getAuthority).toList()
        );
    }

    @GetMapping("/api/admin")
    @SecurityRequirement(name = "basicAuth")
    public Map<String, String> adminApi() {
        return Map.of("message", "Admin access granted");
    }

    @PostMapping("/api/secure")
    @SecurityRequirement(name = "basicAuth")
    public Map<String, String> writeApi() {
        return Map.of("message", "POST accepted: authentication and CSRF checks passed");
    }
}
