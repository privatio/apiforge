package com.apiforge.workspace.report;

import java.time.LocalDateTime;

/** Report exchanged with the Report Service (decoupled from the JAXB generated classes). */
public record ReportPayload(
        String executionId,
        String campaignName,
        int totalRequests,
        int successCount,
        int failureCount,
        long totalDurationMs,
        String status,              // COMPLETED | PARTIAL | FAILED
        LocalDateTime archivedAt) { // only filled by GetReport
}
