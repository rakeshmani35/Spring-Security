package com.example.securityjpa.controller;

import com.example.securityjpa.dto.RegisterRequest;
import com.example.securityjpa.dto.UserResponse;
import com.example.securityjpa.service.RegistrationService;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/public")
public class PublicController {
    private final RegistrationService registration;

    public PublicController(RegistrationService registration) { this.registration = registration; }

    @GetMapping("/hello")
    public Map<String, String> hello() { return Map.of("message", "Public API - no authentication required"); }

    @GetMapping("/csrf")
    public Map<String, String> csrf(@Parameter(hidden = true) CsrfToken token) {
        return Map.of("headerName", token.getHeaderName(), "token", token.getToken());
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody RegisterRequest request) {
        return registration.register(request);
    }
}
