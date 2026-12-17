package com.apiforge.workspace.service;

import com.apiforge.workspace.domain.ReportSubmissionEntity;
import com.apiforge.workspace.domain.ReportSubmissionRepository;
import com.apiforge.workspace.domain.RunEntity;
import com.apiforge.workspace.dto.Dtos.ReportView;
import com.apiforge.workspace.exception.NotFoundException;
import com.apiforge.workspace.report.ReportPayload;
import com.apiforge.workspace.report.ResilientReportGateway;
import com.apiforge.workspace.report.SubmitResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Prepares reports, submits them to the Report Service (SOAP) and keeps them PENDING
 * in the Workspace database when the service is unavailable. A scheduled job retries them.
 */
@Service
public class ReportSubmissionService {

    private static final Logger log = LoggerFactory.getLogger(ReportSubmissionService.class);

    private final ReportSubmissionRepository submissions;
    private final ResilientReportGateway gateway;
    private final Duration retryInterval;

    public ReportSubmissionService(ReportSubmissionRepository submissions, ResilientReportGateway gateway,
                                   @Value("${workspace.report.retry-interval-ms}") long retryIntervalMs) {
        this.submissions = submissions;
        this.gateway = gateway;
        this.retryInterval = Duration.ofMillis(retryIntervalMs);
    }

    /** Stores the report as PENDING first (so it can never be lost), then tries to submit it. */
    public ReportSubmissionEntity createAndAttempt(RunEntity run) {
        ReportSubmissionEntity submission = submissions.save(new ReportSubmissionEntity(
                run.getId().toString(),
                run.getCampaignName(),
                run.getCompleted(),
                run.getSuccessCount(),
                run.getFailureCount(),
                run.getTotalDurationMs(),
                reportStatusOf(run),
                LocalDateTime.now().plus(retryInterval)));
        return attempt(submission);
    }

    /** One submission attempt; updates the stored state according to the outcome. */
    ReportSubmissionEntity attempt(ReportSubmissionEntity submission) {
        SubmitResult result = gateway.submit(submission.toPayload());
        switch (result) {
            case SUBMITTED -> submission.markSubmitted();
            case REJECTED -> submission.markRejected("Report refused by the Report Service");
            case UNAVAILABLE -> submission.markAttemptFailed("Report Service unavailable",
                    LocalDateTime.now().plus(retryInterval));
        }
        return submissions.save(submission);
    }

    @Scheduled(fixedDelayString = "${workspace.report.retry-interval-ms}")
    public void retryPending() {
        retryDue(LocalDateTime.now());
    }

    /** Retries every PENDING report whose next attempt is due. Returns how many were attempted. */
    public int retryDue(LocalDateTime now) {
        List<ReportSubmissionEntity> due =
                submissions.findByStatusAndNextAttemptAtBefore(ReportSubmissionEntity.PENDING, now);
        for (ReportSubmissionEntity s : due) {
            ReportSubmissionEntity updated = attempt(s);
            log.info("Retry of report {} -> {}", s.getExecutionId(), updated.getStatus());
        }
        return due.size();
    }

    public List<ReportView> list() {
        return submissions.findAllByOrderByCreatedAtDesc().stream().map(ReportView::fromSubmission).toList();
    }

    /**
     * Archived reports are read from the Report Service (SOAP GetReport).
     * A report that is still PENDING exists only locally and is returned from here.
     */
    public ReportView get(String executionId) {
        ReportSubmissionEntity submission = submissions.findById(executionId)
                .orElseThrow(() -> new NotFoundException("No report for execution " + executionId));
        if (!ReportSubmissionEntity.SUBMITTED.equals(submission.getStatus())) {
            return ReportView.fromSubmission(submission);
        }
        Optional<ReportPayload> archived = gateway.get(executionId);
        return archived.map(p -> ReportView.fromArchived(p, submission))
                .orElseGet(() -> ReportView.fromSubmission(submission));
    }

    public Optional<String> statusOf(String executionId) {
        return submissions.findById(executionId).map(ReportSubmissionEntity::getStatus);
    }

    static String reportStatusOf(RunEntity run) {
        if (RunEntity.FAILED.equals(run.getStatus())) {
            return run.getCompleted() == 0 ? "FAILED" : "PARTIAL";
        }
        return "COMPLETED";
    }
}
