package com.apiforge.workspace.report;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Retry with backoff, circuit breaker and fallback around the SOAP call. */
@SpringBootTest
@ActiveProfiles("test")
class ResilientReportGatewayIT {

    @Autowired
    ResilientReportGateway gateway;
    @Autowired
    CircuitBreakerRegistry registry;

    @MockBean
    ReportSoapClient client;

    private final ReportPayload payload =
            new ReportPayload("exec-1", "Smoke", 2, 1, 1, 100, "COMPLETED", null);

    @BeforeEach
    void resetBreaker() {
        registry.circuitBreaker("reportSoap").reset();
    }

    @Test
    void success_isReturnedDirectly() {
        when(client.submit(any())).thenReturn(SubmitResult.SUBMITTED);
        assertEquals(SubmitResult.SUBMITTED, gateway.submit(payload));
        verify(client, times(1)).submit(any());
    }

    @Test
    void transientFailure_isRetried() {
        when(client.submit(any()))
                .thenThrow(new ReportServiceUnavailableException("down"))
                .thenReturn(SubmitResult.SUBMITTED);
        assertEquals(SubmitResult.SUBMITTED, gateway.submit(payload));
        verify(client, times(2)).submit(any());
    }

    @Test
    void permanentFailure_retriesThreeTimes_thenFallbackKeepsReportPending() {
        when(client.submit(any())).thenThrow(new ReportServiceUnavailableException("down"));
        assertEquals(SubmitResult.UNAVAILABLE, gateway.submit(payload));
        verify(client, times(3)).submit(any()); // max-attempts: 3
    }

    @Test
    void circuitOpens_andFurtherCallsAreShortCircuited() {
        when(client.submit(any())).thenThrow(new ReportServiceUnavailableException("down"));

        gateway.submit(payload); // 3 failures -> breaker opens
        assertEquals(CircuitBreaker.State.OPEN, registry.circuitBreaker("reportSoap").getState());

        assertEquals(SubmitResult.UNAVAILABLE, gateway.submit(payload));
        verify(client, times(3)).submit(any()); // the second call never reached the client
    }

    @Test
    void businessRejection_isNotRetried_andDoesNotTripTheBreaker() {
        when(client.submit(any())).thenThrow(new ReportRejectedException("invalid"));
        assertEquals(SubmitResult.REJECTED, gateway.submit(payload));
        verify(client, times(1)).submit(any());
        assertEquals(CircuitBreaker.State.CLOSED, registry.circuitBreaker("reportSoap").getState());
    }
}
