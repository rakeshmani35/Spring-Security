package com.example.securityjpa.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record RegisterRequest(
        @NotBlank @Pattern(regexp = "[a-z][a-z0-9_.-]{2,63}", message = "Use 3-64 lowercase username characters")
        String username,
        @NotBlank @Pattern(regexp = "[!-~]{12,64}", message = "Use 12-64 printable non-space ASCII characters")
        String password) {}
