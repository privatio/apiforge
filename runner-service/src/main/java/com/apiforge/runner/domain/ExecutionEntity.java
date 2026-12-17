package com.apiforge.runner.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(name = "executions")
public class ExecutionEntity {

    @Id
    @Column(length = 100)
    private String id;

    @Column(name = "collection_id", length = 100)
    private String collectionId;

    @Column(nullable = false, length = 20)
    private String status;

    @Column(nullable = false)
    private int total;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    protected ExecutionEntity() {
    }

    public ExecutionEntity(String id, String collectionId, int total) {
        this.id = id;
        this.collectionId = collectionId;
        this.total = total;
        this.status = "RUNNING";
        this.createdAt = LocalDateTime.now();
    }

    public void restart(String collectionId, int total) {
        this.collectionId = collectionId;
        this.total = total;
        this.status = "RUNNING";
        this.completedAt = null;
    }

    public void complete(String status) {
        this.status = status;
        this.completedAt = LocalDateTime.now();
    }

    public String getId() { return id; }
    public String getCollectionId() { return collectionId; }
    public String getStatus() { return status; }
    public int getTotal() { return total; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getCompletedAt() { return completedAt; }
}
