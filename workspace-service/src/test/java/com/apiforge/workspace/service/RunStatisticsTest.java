package com.apiforge.workspace.service;

import com.apiforge.workspace.domain.RunEntity;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/** Statistics of a run and the status of the report prepared from it (pure unit tests). */
class RunStatisticsTest {

    private RunEntity run(int planned) {
        return new RunEntity(UUID.randomUUID(), UUID.randomUUID(), null, "Campaign", planned);
    }

    @Test
    void recordResult_countsSuccessesFailuresAndDuration() {
        RunEntity run = run(3);
        run.recordResult(true, 10);
        run.recordResult(false, 25);
        run.recordResult(true, 5);

        assertEquals(3, run.getCompleted());
        assertEquals(2, run.getSuccessCount());
        assertEquals(1, run.getFailureCount());
        assertEquals(40, run.getTotalDurationMs());
    }

    @Test
    void finish_withoutError_completesTheRun() {
        RunEntity run = run(1);
        run.finish(null);
        assertEquals(RunEntity.COMPLETED, run.getStatus());
        assertNull(run.getError());
        assertNotNull(run.getCompletedAt());
    }

    @Test
    void finish_withError_failsTheRun_andTruncatesLongMessages() {
        RunEntity run = run(1);
        run.finish("x".repeat(5000));
        assertEquals(RunEntity.FAILED, run.getStatus());
        assertEquals(1000, run.getError().length());
    }

    @Test
    void reportStatus_isCompletedForACompletedRun() {
        RunEntity run = run(2);
        run.recordResult(true, 1);
        run.recordResult(false, 1); // failed requests do not make the *report* fail
        run.finish(null);
        assertEquals("COMPLETED", ReportSubmissionService.reportStatusOf(run));
    }

    @Test
    void reportStatus_isPartialWhenTheRunBrokeAfterSomeResults() {
        RunEntity run = run(5);
        run.recordResult(true, 1);
        run.finish("Runner Service unavailable");
        assertEquals("PARTIAL", ReportSubmissionService.reportStatusOf(run));
    }

    @Test
    void reportStatus_isFailedWhenTheRunBrokeBeforeAnyResult() {
        RunEntity run = run(5);
        run.finish("Runner Service unavailable");
        assertEquals("FAILED", ReportSubmissionService.reportStatusOf(run));
    }
}
