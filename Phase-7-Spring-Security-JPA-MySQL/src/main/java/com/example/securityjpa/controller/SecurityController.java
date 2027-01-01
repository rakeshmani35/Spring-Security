package com.example.securityjpa.controller;

import com.example.securityjpa.dto.UserResponse;
import com.example.securityjpa.security.CustomUserDetails;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api")
@SecurityRequirement(name = "basicAuth")
public class SecurityController {
    @GetMapping("/me")
    public UserResponse me(@Parameter(hidden = true) Authentication authentication) {
        CustomUserDetails principal = (CustomUserDetails) authentication.getPrincipal();
        return new UserResponse(principal.getId(), principal.getUsername(),
                authentication.getAuthorities().stream().map(a -> a.getAuthority()).sorted().toList());
    }

    @GetMapping("/user/profile")
    public Map<String, String> profile() {
        return Map.of("message", "USER or ADMIN role accepted");
    }

    @GetMapping("/admin/dashboard")
    public Map<String, String> admin() { return Map.of("message", "ADMIN role accepted"); }

    @GetMapping("/reports")
    @PreAuthorize("hasAuthority('REPORT_READ')")
    public Map<String, String> reports() { return Map.of("message", "REPORT_READ permission accepted"); }

    @GetMapping("/management")
    @PreAuthorize("hasAuthority('USER_MANAGE')")
    public Map<String, String> management() { return Map.of("message", "USER_MANAGE permission accepted"); }
}
