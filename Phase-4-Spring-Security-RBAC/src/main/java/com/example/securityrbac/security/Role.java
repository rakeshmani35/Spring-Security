package com.example.securityrbac.security;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.ArrayList;
import java.util.List;

import static com.example.securityrbac.security.Permission.*;

public enum Role {
    USER(REPORT_READ),
    AUDITOR(REPORT_READ),
    MANAGER(REPORT_READ, REPORT_CREATE, REPORT_APPROVE),
    ADMIN(REPORT_READ, REPORT_CREATE, REPORT_APPROVE, REPORT_DELETE);

    private final List<Permission> permissions;

    Role(Permission... permissions) {
        this.permissions = List.of(permissions);
    }

    public List<GrantedAuthority> authorities() {
        List<GrantedAuthority> authorities = new ArrayList<>();
        // A role is also a GrantedAuthority, conventionally prefixed with ROLE_.
        authorities.add(new SimpleGrantedAuthority("ROLE_" + name()));
        permissions.forEach(p -> authorities.add(new SimpleGrantedAuthority(p.authority())));
        return List.copyOf(authorities);
    }
}
