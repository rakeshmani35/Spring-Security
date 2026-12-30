package com.example.securityformlogin;

import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;
import java.time.Instant;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class SessionController {

    // Lets Postman retrieve a CSRF token using its own session cookie.
    @GetMapping("/csrf")
    Map<String, String> csrf(CsrfToken token) {
        return Map.of("token", token.getToken(), "headerName", token.getHeaderName(),
                "parameterName", token.getParameterName());
    }

    @GetMapping("/me")
    Map<String, Object> me(Authentication auth) {
        return Map.of("username", auth.getName(), "authenticated", auth.isAuthenticated(),
                "authorities", auth.getAuthorities().stream()
                        .map(GrantedAuthority::getAuthority).toList());
    }

    @GetMapping("/session")
    Map<String, Object> session(HttpSession session) {
        // Never return the raw session ID in an API response.
        return Map.of("createdAt", Instant.ofEpochMilli(session.getCreationTime()).toString(),
                "lastAccessedAt", Instant.ofEpochMilli(session.getLastAccessedTime()).toString(),
                "maxInactiveIntervalSeconds", session.getMaxInactiveInterval());
    }

    @PostMapping("/session/note")
    Map<String, String> saveNote(@RequestParam String note, HttpSession session) {
        session.setAttribute("note", note);
        return Map.of("note", note);
    }

    @GetMapping("/session/note")
    Map<String, String> readNote(HttpSession session) {
        Object note = session.getAttribute("note");
        return Map.of("note", note == null ? "" : note.toString());
    }

    @GetMapping("/admin/status")
    Map<String, String> adminStatus() {
        return Map.of("status", "admin access granted");
    }
}
