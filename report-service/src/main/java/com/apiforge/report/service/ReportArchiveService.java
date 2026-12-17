package com.apiforge.report.service;

import com.apiforge.report.domain.ReportEntity;
import com.apiforge.report.domain.ReportRepository;
import com.apiforge.report.fault.DuplicateReportException;
import com.apiforge.report.fault.ExecutionNotFoundException;
import com.apiforge.report.fault.InvalidReportPayloadException;
import com.apiforge.report.generated.Report;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class ReportArchiveService {

    private static final Logger log = LoggerFactory.getLogger(ReportArchiveService.class);

    private final ReportRepository repository;

    public ReportArchiveService(ReportRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public ReportEntity submit(Report report) {
        validate(report);
        if (repository.existsById(report.getExecutionId())) {
            throw new DuplicateReportException(report.getExecutionId());
        }
        ReportEntity entity = new ReportEntity(
                report.getExecutionId(),
                report.getCampaignName(),
                report.getTotalRequests(),
                report.getSuccessCount(),
                report.getFailureCount(),
                report.getTotalDurationMs(),
                report.getStatus().value(),
                LocalDateTime.now());
        ReportEntity saved = repository.save(entity);
        log.info("Report archived for execution {}", saved.getExecutionId());
        return saved;
    }

    @Transactional(readOnly = true)
    public ReportEntity get(String executionId) {
        if (executionId == null || executionId.isBlank()) {
            throw new InvalidReportPayloadException("executionId is required");
        }
        return repository.findById(executionId)
                .orElseThrow(() -> new ExecutionNotFoundException(executionId));
    }

    @Transactional(readOnly = true)
    public List<ReportEntity> list() {
        return repository.findAllByOrderByArchivedAtDesc();
    }

    void validate(Report r) {
        if (r == null) {
            throw new InvalidReportPayloadException("report is required");
        }
        if (isBlank(r.getExecutionId()) || r.getExecutionId().length() > 100) {
            throw new InvalidReportPayloadException("executionId is required (max 100 chars)");
        }
        if (isBlank(r.getCampaignName())) {
            throw new InvalidReportPayloadException("campaignName is required");
        }
        if (r.getStatus() == null) {
            throw new InvalidReportPayloadException("status is required");
        }
        if (r.getTotalRequests() < 0 || r.getSuccessCount() < 0 || r.getFailureCount() < 0
                || r.getTotalDurationMs() < 0) {
            throw new InvalidReportPayloadException("counts and duration must not be negative");
        }
        if (r.getSuccessCount() + r.getFailureCount() != r.getTotalRequests()) {
            throw new InvalidReportPayloadException(
                    "successCount + failureCount must equal totalRequests");
        }
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
