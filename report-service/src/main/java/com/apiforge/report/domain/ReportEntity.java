package com.apiforge.report.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(name = "reports")
public class ReportEntity {

    @Id
    @Column(name = "execution_id", length = 100)
    private String executionId;

    @Column(name = "campaign_name", nullable = false)
    private String campaignName;

    @Column(name = "total_requests", nullable = false)
    private int totalRequests;

    @Column(name = "success_count", nullable = false)
    private int successCount;

    @Column(name = "failure_count", nullable = false)
    private int failureCount;

    @Column(name = "total_duration_ms", nullable = false)
    private long totalDurationMs;

    @Column(nullable = false, length = 20)
    private String status;

    @Column(name = "archived_at", nullable = false)
    private LocalDateTime archivedAt;

    protected ReportEntity() {
    }

    public ReportEntity(String executionId, String campaignName, int totalRequests, int successCount,
                        int failureCount, long totalDurationMs, String status, LocalDateTime archivedAt) {
        this.executionId = executionId;
        this.campaignName = campaignName;
        this.totalRequests = totalRequests;
        this.successCount = successCount;
        this.failureCount = failureCount;
        this.totalDurationMs = totalDurationMs;
        this.status = status;
        this.archivedAt = archivedAt;
    }

    public String getExecutionId() { return executionId; }
    public String getCampaignName() { return campaignName; }
    public int getTotalRequests() { return totalRequests; }
    public int getSuccessCount() { return successCount; }
    public int getFailureCount() { return failureCount; }
    public long getTotalDurationMs() { return totalDurationMs; }
    public String getStatus() { return status; }
    public LocalDateTime getArchivedAt() { return archivedAt; }
}
