package com.apiforge.workspace.domain;

import com.apiforge.workspace.report.ReportPayload;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/** A report to send (or already sent) to the Report Service. PENDING until archived. */
@Entity
@Table(name = "report_submissions")
public class ReportSubmissionEntity {

    public static final String PENDING = "PENDING";
    public static final String SUBMITTED = "SUBMITTED";
    /** The Report Service refused the payload (InvalidReportPayload): never retried. */
    public static final String REJECTED = "REJECTED";

    @Id
    @Column(name = "execution_id", length = 100)
    private String executionId;

    @Column(name = "campaign_name", nullable = false, length = 512)
    private String campaignName;

    @Column(name = "total_requests", nullable = false)
    private int totalRequests;

    @Column(name = "success_count", nullable = false)
    private int successCount;

    @Column(name = "failure_count", nullable = false)
    private int failureCount;

    @Column(name = "total_duration_ms", nullable = false)
    private long totalDurationMs;

    /** COMPLETED, PARTIAL or FAILED (the XSD ReportStatus). */
    @Column(name = "report_status", nullable = false, length = 20)
    private String reportStatus;

    @Column(nullable = false, length = 20)
    private String status;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "last_error", length = 1000)
    private String lastError;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

    @Column(name = "next_attempt_at", nullable = false)
    private LocalDateTime nextAttemptAt;

    protected ReportSubmissionEntity() {
    }

    public ReportSubmissionEntity(String executionId, String campaignName, int totalRequests, int successCount,
                                  int failureCount, long totalDurationMs, String reportStatus,
                                  LocalDateTime nextAttemptAt) {
        this.executionId = executionId;
        this.campaignName = campaignName;
        this.totalRequests = totalRequests;
        this.successCount = successCount;
        this.failureCount = failureCount;
        this.totalDurationMs = totalDurationMs;
        this.reportStatus = reportStatus;
        this.status = PENDING;
        this.createdAt = LocalDateTime.now();
        this.nextAttemptAt = nextAttemptAt;
    }

    public ReportPayload toPayload() {
        return new ReportPayload(executionId, campaignName, totalRequests, successCount, failureCount,
                totalDurationMs, reportStatus, null);
    }

    public void markSubmitted() {
        this.attempts++;
        this.status = SUBMITTED;
        this.lastError = null;
        this.submittedAt = LocalDateTime.now();
    }

    public void markRejected(String error) {
        this.attempts++;
        this.status = REJECTED;
        this.lastError = truncate(error);
    }

    public void markAttemptFailed(String error, LocalDateTime nextAttemptAt) {
        this.attempts++;
        this.lastError = truncate(error);
        this.nextAttemptAt = nextAttemptAt;
    }

    private static String truncate(String s) {
        return s == null ? null : (s.length() > 1000 ? s.substring(0, 1000) : s);
    }

    public String getExecutionId() { return executionId; }
    public String getCampaignName() { return campaignName; }
    public int getTotalRequests() { return totalRequests; }
    public int getSuccessCount() { return successCount; }
    public int getFailureCount() { return failureCount; }
    public long getTotalDurationMs() { return totalDurationMs; }
    public String getReportStatus() { return reportStatus; }
    public String getStatus() { return status; }
    public int getAttempts() { return attempts; }
    public String getLastError() { return lastError; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public LocalDateTime getNextAttemptAt() { return nextAttemptAt; }
}
