package com.example.securityrbac.controller;

import com.example.securityrbac.model.CreateReport;
import com.example.securityrbac.model.Report;
import com.example.securityrbac.service.ReportService;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/reports")
@SecurityRequirement(name = "basicAuth")
public class ReportController {

    private final ReportService reports;

    public ReportController(ReportService reports) {
        this.reports = reports;
    }

    @GetMapping
    public List<Report> list() {
        return reports.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Parameter(name = "X-CSRF-TOKEN", in = ParameterIn.HEADER, required = true,
            description = "Token from GET /api/csrf in the same session")
    public Report create(@RequestBody CreateReport request) {
        return reports.create(request.title());
    }

    @PostMapping("/{id}/approve")
    @Parameter(name = "X-CSRF-TOKEN", in = ParameterIn.HEADER, required = true)
    public Report approve(@PathVariable long id) {
        return reports.approve(id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Parameter(name = "X-CSRF-TOKEN", in = ParameterIn.HEADER, required = true)
    public void delete(@PathVariable long id) {
        reports.delete(id);
    }
}
