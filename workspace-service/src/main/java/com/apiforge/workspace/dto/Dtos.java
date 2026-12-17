package com.apiforge.workspace.dto;

import com.apiforge.runner.grpc.Header;
import com.apiforge.runner.grpc.RunResult;
import com.apiforge.workspace.domain.CollectionEntity;
import com.apiforge.workspace.domain.EnvironmentEntity;
import com.apiforge.workspace.domain.ReportSubmissionEntity;
import com.apiforge.workspace.domain.RequestType;
import com.apiforge.workspace.domain.RunEntity;
import com.apiforge.workspace.domain.SavedRequestEntity;
import com.apiforge.workspace.report.ReportPayload;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Request and response bodies of the REST API. */
public final class Dtos {

    private Dtos() {
    }

    // ---------- Collections ----------

    public record CollectionInput(
            @NotBlank @Size(max = 255) String name,
            @Size(max = 2000) String description) {
    }

    public record CollectionView(UUID id, String name, String description, LocalDateTime createdAt) {
        public static CollectionView from(CollectionEntity c) {
            return new CollectionView(c.getId(), c.getName(), c.getDescription(), c.getCreatedAt());
        }
    }

    // ---------- Saved requests ----------

    public record RequestInput(
            @NotBlank @Size(max = 255) String name,
            @NotNull RequestType type,
            @Pattern(regexp = "(?i)GET|POST|PUT|PATCH|DELETE|HEAD|OPTIONS",
                    message = "must be GET, POST, PUT, PATCH, DELETE, HEAD or OPTIONS") String method,
            @NotBlank @Size(max = 2000)
            @Pattern(regexp = "^(https?://|\\{\\{).+",
                    message = "must start with http://, https:// or a {{variable}}") String url,
            Map<String, String> headers,
            @Size(max = 1_000_000) String body,
            @Size(max = 500) String soapAction,
            @Min(0) @Max(60_000) Integer timeoutMs) {
    }

    public record RequestView(UUID id, UUID collectionId, String name, RequestType type, String method,
                              String url, Map<String, String> headers, String body, String soapAction,
                              Integer timeoutMs, int position) {
        public static RequestView from(SavedRequestEntity r) {
            return new RequestView(r.getId(), r.getCollectionId(), r.getName(), r.getType(), r.getMethod(),
                    r.getUrl(), r.getHeaders(), r.getBody(), r.getSoapAction(), r.getTimeoutMs(),
                    r.getPosition());
        }
    }

    // ---------- Environments ----------

    public record EnvironmentInput(
            @NotBlank @Size(max = 255) String name,
            Map<String, String> variables) {
    }

    public record EnvironmentView(UUID id, String name, Map<String, String> variables) {
        public static EnvironmentView from(EnvironmentEntity e) {
            return new EnvironmentView(e.getId(), e.getName(), e.getVariables());
        }
    }

    // ---------- Runs ----------

    /** Optional body of POST .../runs. */
    public record RunInput(UUID environmentId) {
    }

    public record RunCreated(UUID runId, String status, int total, String eventsUrl) {
    }

    public record RunStatusView(UUID runId, UUID collectionId, String campaignName, String status, int total,
                                int completed, int successCount, int failureCount, long totalDurationMs,
                                LocalDateTime startedAt, LocalDateTime completedAt, String error,
                                String reportStatus) {
        public static RunStatusView from(RunEntity r, String reportStatus) {
            return new RunStatusView(r.getId(), r.getCollectionId(), r.getCampaignName(), r.getStatus(),
                    r.getPlanned(), r.getCompleted(), r.getSuccessCount(), r.getFailureCount(),
                    r.getTotalDurationMs(), r.getStartedAt(), r.getCompletedAt(), r.getError(), reportStatus);
        }
    }

    /** One result, as relayed to the frontend through SSE. */
    public record RunResultView(String requestId, String requestName, String status, int httpStatus,
                                long durationMs, long responseSizeBytes, Map<String, String> headers,
                                String bodyPreview, String errorMessage, int index, int total, boolean last) {
        public static RunResultView from(RunResult r) {
            Map<String, String> headers = new LinkedHashMap<>();
            for (Header h : r.getResponseHeadersList()) {
                headers.put(h.getName(), h.getValue());
            }
            return new RunResultView(r.getRequestId(), r.getRequestName(), r.getStatus().name(),
                    r.getHttpStatus(), r.getDurationMs(), r.getResponseSizeBytes(), headers,
                    r.getResponseBodyPreview(), r.getErrorMessage(), r.getIndex(), r.getTotal(), r.getLast());
        }
    }

    // ---------- Reports ----------

    /**
     * submissionStatus: PENDING (not yet archived), SUBMITTED (archived) or REJECTED.
     * archivedAt is only known once the Report Service has returned the report.
     */
    public record ReportView(String executionId, String campaignName, int totalRequests, int successCount,
                             int failureCount, long totalDurationMs, String reportStatus,
                             String submissionStatus, int attempts, String lastError,
                             LocalDateTime archivedAt) {

        public static ReportView fromSubmission(ReportSubmissionEntity s) {
            return new ReportView(s.getExecutionId(), s.getCampaignName(), s.getTotalRequests(),
                    s.getSuccessCount(), s.getFailureCount(), s.getTotalDurationMs(), s.getReportStatus(),
                    s.getStatus(), s.getAttempts(), s.getLastError(), s.getSubmittedAt());
        }

        public static ReportView fromArchived(ReportPayload p, ReportSubmissionEntity s) {
            return new ReportView(p.executionId(), p.campaignName(), p.totalRequests(), p.successCount(),
                    p.failureCount(), p.totalDurationMs(), p.status(), s.getStatus(), s.getAttempts(),
                    s.getLastError(), p.archivedAt());
        }
    }
}
