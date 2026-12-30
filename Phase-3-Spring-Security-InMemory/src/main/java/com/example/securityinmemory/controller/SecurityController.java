package com.example.securityinmemory.controller;

import com.example.securityinmemory.service.ReportService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class SecurityController {
    private final ReportService reportService;

    public SecurityController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/public")
    public Map<String, String> publicEndpoint() {
        return Map.of("message", "Public endpoint");
    }

    @GetMapping("/me")
    @SecurityRequirement(name = "basicAuth")
    public Map<String, Object> currentUser(Authentication authentication) {
        return Map.of("username", authentication.getName(),
                "authorities", authentication.getAuthorities().stream()
                        .map(GrantedAuthority::getAuthority).sorted().toList());
    }

    @GetMapping("/user/profile")
    @SecurityRequirement(name = "basicAuth")
    public Map<String, String> userProfile() {
        return Map.of("message", "USER role accepted");
    }

    @GetMapping("/manager/dashboard")
    @SecurityRequirement(name = "basicAuth")
    public Map<String, String> managerDashboard() {
        return Map.of("message", "MANAGER role accepted");
    }

    @GetMapping("/admin/dashboard")
    @SecurityRequirement(name = "basicAuth")
    public Map<String, String> adminDashboard() {
        return Map.of("message", "ADMIN role accepted");
    }

    @GetMapping("/reports")
    @SecurityRequirement(name = "basicAuth")
    public Map<String, String> readReport() {
        return reportService.readReport();
    }

    // A read-only permission probe to demonstrate report:write in Swagger.
    // This endpoint does not change data; an actual write should use POST/PUT.
    @GetMapping("/reports/write-permission")
    @SecurityRequirement(name = "basicAuth")
    public Map<String, String> checkWritePermission() {
        return reportService.writeReport();
    }

    @PostMapping("/reports")
    @SecurityRequirement(name = "basicAuth")
    public Map<String, String> submitReport() {
        return reportService.writeReport();
    }
}
