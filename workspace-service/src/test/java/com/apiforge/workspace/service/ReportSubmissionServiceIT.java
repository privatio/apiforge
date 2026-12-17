package com.apiforge.workspace.service;

import com.apiforge.workspace.domain.ReportSubmissionEntity;
import com.apiforge.workspace.domain.ReportSubmissionRepository;
import com.apiforge.workspace.domain.RunEntity;
import com.apiforge.workspace.report.ResilientReportGateway;
import com.apiforge.workspace.report.SubmitResult;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** F11: PENDING reports are kept in the Workspace database and retried later. */
@SpringBootTest
@ActiveProfiles("test")
class ReportSubmissionServiceIT {

    @Autowired
    ReportSubmissionService service;
    @Autowired
    ReportSubmissionRepository repository;

    @MockBean
    ResilientReportGateway gateway;

    private RunEntity finishedRun() {
        RunEntity run = new RunEntity(UUID.randomUUID(), UUID.randomUUID(), null, "Smoke tests", 2);
        run.recordResult(true, 20);
        run.recordResult(false, 30);
        run.finish(null);
        return run;
    }

    @Test
    void unavailableService_keepsReportPending_thenRetrySubmitsIt() {
        RunEntity run = finishedRun();
        String id = run.getId().toString();

        when(gateway.submit(any())).thenReturn(SubmitResult.UNAVAILABLE);
        ReportSubmissionEntity first = service.createAndAttempt(run);

        assertEquals(ReportSubmissionEntity.PENDING, first.getStatus());
        assertEquals(1, first.getAttempts());
        assertEquals(2, first.getTotalRequests());
        assertEquals(1, first.getSuccessCount());
        assertEquals(1, first.getFailureCount());
        assertEquals("COMPLETED", first.getReportStatus());

        // Report Service is back: the periodic job resubmits what is due
        when(gateway.submit(any())).thenReturn(SubmitResult.SUBMITTED);
        service.retryDue(LocalDateTime.now().plusDays(1));

        ReportSubmissionEntity after = repository.findById(id).orElseThrow();
        assertEquals(ReportSubmissionEntity.SUBMITTED, after.getStatus());
        assertEquals(2, after.getAttempts());
        assertNotNull(after.getSubmittedAt());
    }

    @Test
    void submittedReport_isNotRetried() {
        when(gateway.submit(any())).thenReturn(SubmitResult.SUBMITTED);
        service.createAndAttempt(finishedRun());

        service.retryDue(LocalDateTime.now().plusDays(1));

        verify(gateway, times(1)).submit(any());
    }

    @Test
    void rejectedReport_isNeverRetried() {
        RunEntity run = finishedRun();
        when(gateway.submit(any())).thenReturn(SubmitResult.REJECTED);

        ReportSubmissionEntity s = service.createAndAttempt(run);
        assertEquals(ReportSubmissionEntity.REJECTED, s.getStatus());

        assertEquals(0, service.retryDue(LocalDateTime.now().plusDays(1)));
    }

    @Test
    void failedRunWithoutResults_isReportedAsFailed() {
        RunEntity run = new RunEntity(UUID.randomUUID(), UUID.randomUUID(), null, "Broken", 3);
        run.finish("Runner Service unavailable");
        when(gateway.submit(any())).thenReturn(SubmitResult.SUBMITTED);

        ReportSubmissionEntity s = service.createAndAttempt(run);

        assertEquals("FAILED", s.getReportStatus());
        assertEquals(0, s.getTotalRequests());
    }
}
