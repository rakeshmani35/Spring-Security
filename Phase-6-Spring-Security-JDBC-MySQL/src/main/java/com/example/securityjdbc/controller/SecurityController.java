package com.example.securityjdbc.controller;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class SecurityController {
    @GetMapping("/public")
    public Map<String, String> publicApi() {
        return Map.of("message", "Public endpoint");
    }

    @GetMapping("/me")
    @SecurityRequirement(name = "basicAuth")
    public Map<String, Object> me(Authentication authentication) {
        return Map.of("username", authentication.getName(), "authorities",
                authentication.getAuthorities().stream().map(GrantedAuthority::getAuthority).toList());
    }

    @GetMapping("/user")
    @SecurityRequirement(name = "basicAuth")
    public Map<String, String> user() {
        return Map.of("message", "USER access granted");
    }

    @GetMapping("/admin")
    @SecurityRequirement(name = "basicAuth")
    public Map<String, String> admin() {
        return Map.of("message", "ADMIN access granted");
    }
}
