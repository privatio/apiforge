package com.apiforge.report.service;

import com.apiforge.report.domain.ReportEntity;
import com.apiforge.report.domain.ReportRepository;
import com.apiforge.report.fault.DuplicateReportException;
import com.apiforge.report.fault.ExecutionNotFoundException;
import com.apiforge.report.fault.InvalidReportPayloadException;
import com.apiforge.report.generated.Report;
import com.apiforge.report.generated.ReportStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReportArchiveServiceTest {

    @Mock
    ReportRepository repository;

    ReportArchiveService service;

    @BeforeEach
    void setUp() {
        service = new ReportArchiveService(repository);
    }

    private Report validReport() {
        Report r = new Report();
        r.setExecutionId("exec-1");
        r.setCampaignName("Smoke tests");
        r.setTotalRequests(5);
        r.setSuccessCount(4);
        r.setFailureCount(1);
        r.setTotalDurationMs(1234);
        r.setStatus(ReportStatus.COMPLETED);
        return r;
    }

    @Test
    void submit_savesValidReport() {
        when(repository.existsById("exec-1")).thenReturn(false);
        when(repository.save(any(ReportEntity.class))).thenAnswer(i -> i.getArgument(0));

        ReportEntity saved = service.submit(validReport());

        assertEquals("exec-1", saved.getExecutionId());
        assertEquals("COMPLETED", saved.getStatus());
        verify(repository).save(any(ReportEntity.class));
    }

    @Test
    void submit_rejectsInconsistentCounts() {
        Report r = validReport();
        r.setSuccessCount(1);
        assertThrows(InvalidReportPayloadException.class, () -> service.submit(r));
        verify(repository, never()).save(any());
    }

    @Test
    void submit_rejectsBlankExecutionId() {
        Report r = validReport();
        r.setExecutionId(" ");
        assertThrows(InvalidReportPayloadException.class, () -> service.submit(r));
    }

    @Test
    void submit_rejectsDuplicate() {
        when(repository.existsById("exec-1")).thenReturn(true);
        assertThrows(DuplicateReportException.class, () -> service.submit(validReport()));
        verify(repository, never()).save(any());
    }

    @Test
    void get_throwsWhenMissing() {
        when(repository.findById("nope")).thenReturn(Optional.empty());
        assertThrows(ExecutionNotFoundException.class, () -> service.get("nope"));
    }
}
