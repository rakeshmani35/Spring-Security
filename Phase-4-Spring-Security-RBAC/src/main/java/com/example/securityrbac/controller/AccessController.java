package com.example.securityrbac.controller;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class AccessController {

    @GetMapping("/api/public")
    public Map<String, String> publicEndpoint() {
        return Map.of("message", "Public endpoint");
    }

    @GetMapping("/dashboard")
    public Map<String, Object> dashboard(Authentication authentication) {
        return identity(authentication);
    }

    @SecurityRequirement(name = "basicAuth")
    @GetMapping("/api/me")
    public Map<String, Object> me(Authentication authentication) {
        return identity(authentication);
    }

    @SecurityRequirement(name = "basicAuth")
    @GetMapping("/api/admin")
    public Map<String, String> admin() {
        return Map.of("message", "ADMIN role granted");
    }

    @SecurityRequirement(name = "basicAuth")
    @GetMapping("/api/management")
    public Map<String, String> management() {
        return Map.of("message", "MANAGER or ADMIN role granted");
    }

    @SecurityRequirement(name = "basicAuth")
    @GetMapping("/api/approval-access")
    public Map<String, String> approvalAccess() {
        return Map.of("message", "report:approve authority granted");
    }

    @SecurityRequirement(name = "basicAuth")
    @GetMapping("/api/csrf")
    public Map<String, String> csrf(CsrfToken token) {
        return Map.of("headerName", token.getHeaderName(), "token", token.getToken());
    }

    private Map<String, Object> identity(Authentication authentication) {
        return Map.of(
                "username", authentication.getName(),
                "authorities", authentication.getAuthorities().stream().map(GrantedAuthority::getAuthority).sorted().toList());
    }
}
