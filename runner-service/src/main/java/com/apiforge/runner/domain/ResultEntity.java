package com.apiforge.runner.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(name = "execution_results")
public class ResultEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "execution_id", nullable = false, length = 100)
    private String executionId;

    @Column(name = "idx", nullable = false)
    private int index;

    @Column(name = "request_id", length = 100)
    private String requestId;

    @Column(name = "request_name")
    private String requestName;

    @Column(nullable = false, length = 20)
    private String status;

    @Column(name = "http_status", nullable = false)
    private int httpStatus;

    @Column(name = "duration_ms", nullable = false)
    private long durationMs;

    @Column(name = "response_size_bytes", nullable = false)
    private long responseSizeBytes;

    @Column(name = "response_headers", columnDefinition = "TEXT")
    private String responseHeaders;

    @Column(name = "response_body_preview", columnDefinition = "TEXT")
    private String responseBodyPreview;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    protected ResultEntity() {
    }

    public ResultEntity(String executionId, int index, String requestId, String requestName, String status,
                        int httpStatus, long durationMs, long responseSizeBytes, String responseHeaders,
                        String responseBodyPreview, String errorMessage) {
        this.executionId = executionId;
        this.index = index;
        this.requestId = requestId;
        this.requestName = requestName;
        this.status = status;
        this.httpStatus = httpStatus;
        this.durationMs = durationMs;
        this.responseSizeBytes = responseSizeBytes;
        this.responseHeaders = responseHeaders;
        this.responseBodyPreview = responseBodyPreview;
        this.errorMessage = errorMessage;
    }

    public Long getId() { return id; }
    public String getExecutionId() { return executionId; }
    public int getIndex() { return index; }
    public String getRequestId() { return requestId; }
    public String getRequestName() { return requestName; }
    public String getStatus() { return status; }
    public int getHttpStatus() { return httpStatus; }
    public long getDurationMs() { return durationMs; }
    public long getResponseSizeBytes() { return responseSizeBytes; }
    public String getResponseHeaders() { return responseHeaders; }
    public String getResponseBodyPreview() { return responseBodyPreview; }
    public String getErrorMessage() { return errorMessage; }
}
