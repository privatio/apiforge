package com.apiforge.workspace.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.UUID;

/** Reference to an execution. The detailed results are stored by the Runner Service. */
@Entity
@Table(name = "runs")
public class RunEntity {

    public static final String RUNNING = "RUNNING";
    public static final String COMPLETED = "COMPLETED";
    public static final String FAILED = "FAILED";

    @Id
    private UUID id;

    @Column(name = "collection_id", nullable = false)
    private UUID collectionId;

    @Column(name = "environment_id")
    private UUID environmentId;

    @Column(name = "campaign_name", nullable = false, length = 512)
    private String campaignName;

    @Column(nullable = false, length = 20)
    private String status;

    @Column(nullable = false)
    private int planned;

    @Column(nullable = false)
    private int completed;

    @Column(name = "success_count", nullable = false)
    private int successCount;

    @Column(name = "failure_count", nullable = false)
    private int failureCount;

    @Column(name = "total_duration_ms", nullable = false)
    private long totalDurationMs;

    @Column(length = 1000)
    private String error;

    @Column(name = "started_at", nullable = false)
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    protected RunEntity() {
    }

    public RunEntity(UUID id, UUID collectionId, UUID environmentId, String campaignName, int planned) {
        this.id = id;
        this.collectionId = collectionId;
        this.environmentId = environmentId;
        this.campaignName = campaignName;
        this.planned = planned;
        this.status = RUNNING;
        this.startedAt = LocalDateTime.now();
    }

    public void recordResult(boolean success, long durationMs) {
        completed++;
        if (success) {
            successCount++;
        } else {
            failureCount++;
        }
        totalDurationMs += durationMs;
    }

    public void finish(String error) {
        this.error = error == null ? null : (error.length() > 1000 ? error.substring(0, 1000) : error);
        this.status = error == null ? COMPLETED : FAILED;
        this.completedAt = LocalDateTime.now();
    }

    public UUID getId() { return id; }
    public UUID getCollectionId() { return collectionId; }
    public UUID getEnvironmentId() { return environmentId; }
    public String getCampaignName() { return campaignName; }
    public String getStatus() { return status; }
    public int getPlanned() { return planned; }
    public int getCompleted() { return completed; }
    public int getSuccessCount() { return successCount; }
    public int getFailureCount() { return failureCount; }
    public long getTotalDurationMs() { return totalDurationMs; }
    public String getError() { return error; }
    public LocalDateTime getStartedAt() { return startedAt; }
    public LocalDateTime getCompletedAt() { return completedAt; }
}
