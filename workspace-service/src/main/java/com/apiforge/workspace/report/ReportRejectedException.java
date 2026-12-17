package com.apiforge.workspace.report;

/** Business rejection by the Report Service. Ignored by Retry and CircuitBreaker. */
public class ReportRejectedException extends RuntimeException {
    public ReportRejectedException(String message) {
        super(message);
    }
}
