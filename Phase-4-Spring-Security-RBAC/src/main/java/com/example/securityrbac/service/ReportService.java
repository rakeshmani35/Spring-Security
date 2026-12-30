package com.example.securityrbac.service;

import com.example.securityrbac.model.Report;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class ReportService {

    private final ConcurrentMap<Long, Report> reports = new ConcurrentHashMap<>();
    private final AtomicLong ids = new AtomicLong(2);

    public ReportService() {
        reports.put(1L, new Report(1, "Monthly transaction review", "DRAFT"));
        reports.put(2L, new Report(2, "Risk summary", "DRAFT"));
    }

    @PreAuthorize("hasAuthority('report:read')")
    public List<Report> list() {
        return reports.values().stream().sorted(Comparator.comparingLong(Report::id)).toList();
    }

    @PreAuthorize("hasAuthority('report:create')")
    public Report create(String title) {
        if (title == null || title.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Title is required");
        }
        long id = ids.incrementAndGet();
        Report report = new Report(id, title.strip(), "DRAFT");
        reports.put(id, report);
        return report;
    }

    @PreAuthorize("hasAuthority('report:approve')")
    public Report approve(long id) {
        return reports.compute(id, (key, report) -> {
            if (report == null) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Report not found");
            }
            return new Report(id, report.title(), "APPROVED");
        });
    }

    @PreAuthorize("hasAuthority('report:delete')")
    public void delete(long id) {
        if (reports.remove(id) == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Report not found");
        }
    }
}
