package com.example.securityinmemory.service;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import java.util.Map;

@Service
public class ReportService {

    @PreAuthorize("hasAuthority('report:read')")
    public Map<String, String> readReport() {
        return Map.of("message", "Report read allowed");
    }

    @PreAuthorize("hasAuthority('report:write')")
    public Map<String, String> writeReport() {
        return Map.of("message", "Report write permission verified (demo only)");
    }
}
