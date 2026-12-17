package com.apiforge.workspace.report;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Resilience4j around the SOAP calls to the Report Service.
 *
 * Aspect order: Retry (outer) -> CircuitBreaker (inner) -> SOAP call.
 *  - Retry with exponential backoff re-attempts transient failures.
 *  - CircuitBreaker stops calling a service that keeps failing; when it is open the
 *    call fails immediately (CallNotPermittedException, not retried).
 *  - The fallback keeps the report PENDING instead of failing the user's run.
 */
@Component
public class ResilientReportGateway {

    private static final Logger log = LoggerFactory.getLogger(ResilientReportGateway.class);

    private final ReportSoapClient client;

    public ResilientReportGateway(ReportSoapClient client) {
        this.client = client;
    }

    @Retry(name = "reportSoap", fallbackMethod = "submitFallback")
    @CircuitBreaker(name = "reportSoap")
    public SubmitResult submit(ReportPayload payload) {
        return client.submit(payload);
    }

    /** Fallback: the report stays PENDING (or REJECTED for a business refusal). */
    public SubmitResult submitFallback(ReportPayload payload, Throwable cause) {
        if (cause instanceof ReportRejectedException) {
            log.warn("Report {} rejected by Report Service: {}", payload.executionId(), cause.getMessage());
            return SubmitResult.REJECTED;
        }
        log.warn("Report {} kept PENDING, Report Service unavailable: {}", payload.executionId(),
                cause.getMessage());
        return SubmitResult.UNAVAILABLE;
    }

    @CircuitBreaker(name = "reportSoap", fallbackMethod = "getFallback")
    public Optional<ReportPayload> get(String executionId) {
        return client.getReport(executionId);
    }

    public Optional<ReportPayload> getFallback(String executionId, Throwable cause) {
        if (cause instanceof ReportServiceUnavailableException unavailable) {
            throw unavailable;
        }
        throw new ReportServiceUnavailableException("Report Service unavailable", cause);
    }
}
