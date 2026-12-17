package com.apiforge.workspace.report;

public enum SubmitResult {
    /** Archived by the Report Service (a DuplicateReport fault also counts: already archived). */
    SUBMITTED,
    /** The Report Service refused the payload (InvalidReportPayload): do not retry. */
    REJECTED,
    /** Service down, timeout or circuit open: keep the report PENDING and retry later. */
    UNAVAILABLE
}
