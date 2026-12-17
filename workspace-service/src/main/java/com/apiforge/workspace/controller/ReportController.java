package com.apiforge.workspace.controller;

import com.apiforge.workspace.dto.Dtos.ReportView;
import com.apiforge.workspace.service.ReportSubmissionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/reports")
@Tag(name = "Reports", description = "Execution reports archived by the Report Service")
public class ReportController {

    private final ReportSubmissionService service;

    public ReportController(ReportSubmissionService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "List reports with their submission status (PENDING / SUBMITTED / REJECTED)")
    public List<ReportView> list() {
        return service.list();
    }

    @GetMapping("/{executionId}")
    @Operation(summary = "Get a report by execution id (200, 404, 503). Archived reports come from the Report Service via SOAP")
    public ReportView get(@PathVariable String executionId) {
        return service.get(executionId);
    }
}
