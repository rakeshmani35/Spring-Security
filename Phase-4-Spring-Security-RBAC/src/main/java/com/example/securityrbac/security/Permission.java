package com.example.securityrbac.security;

public enum Permission {
    REPORT_READ("report:read"),
    REPORT_CREATE("report:create"),
    REPORT_APPROVE("report:approve"),
    REPORT_DELETE("report:delete");

    private final String authority;

    Permission(String authority) {
        this.authority = authority;
    }

    public String authority() {
        return authority;
    }
}
