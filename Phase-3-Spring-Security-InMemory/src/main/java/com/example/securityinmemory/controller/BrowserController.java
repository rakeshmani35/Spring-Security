package com.example.securityinmemory.controller;

import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.HtmlUtils;

@Hidden
@RestController
public class BrowserController {
    @GetMapping(value = "/", produces = MediaType.TEXT_HTML_VALUE)
    public String home() {
        return """
                <!DOCTYPE html><html lang="en"><head><meta charset="utf-8">
                <title>Phase 3 — InMemory Security</title></head><body>
                <h1>Spring Security InMemory</h1>
                <p>Explore the default login page and custom authentication rules.</p>
                <ul><li><a href="/dashboard">Protected dashboard</a></li>
                <li><a href="/login">Login</a></li>
                <li><a href="/swagger-ui/index.html">Swagger UI</a></li>
                <li><a href="/api/public">Public API</a></li></ul>
                </body></html>
                """;
    }

    @GetMapping(value = "/dashboard", produces = MediaType.TEXT_HTML_VALUE)
    public String dashboard(Authentication auth) {
        return """
                <!DOCTYPE html><html lang="en"><head><meta charset="utf-8">
                <title>Dashboard</title></head><body>
                <h1>Authenticated dashboard</h1>
                <p>Welcome, %s</p><ul>
                <li><a href="/api/me">My identity and authorities</a></li>
                <li><a href="/api/user/profile">User API</a></li>
                <li><a href="/api/manager/dashboard">Manager API</a></li>
                <li><a href="/api/admin/dashboard">Admin API</a></li>
                <li><a href="/logout">Logout (confirmation)</a></li></ul>
                </body></html>
                """.formatted(HtmlUtils.htmlEscape(auth.getName()));
    }
}
