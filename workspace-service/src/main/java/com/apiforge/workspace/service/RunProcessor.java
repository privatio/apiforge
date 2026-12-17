package com.apiforge.workspace.service;

import com.apiforge.runner.grpc.ResultStatus;
import com.apiforge.runner.grpc.RunResult;
import com.apiforge.workspace.domain.ReportSubmissionEntity;
import com.apiforge.workspace.domain.RunEntity;
import com.apiforge.workspace.domain.RunRepository;
import com.apiforge.workspace.dto.Dtos.ReportView;
import com.apiforge.workspace.dto.Dtos.RunResultView;
import com.apiforge.workspace.dto.Dtos.RunStatusView;
import io.grpc.StatusRuntimeException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;

/**
 * Background part of a run: consumes the gRPC results, relays them to the SSE clients,
 * then prepares and submits the summary report.
 * The results always reach the user before (and independently of) the report submission.
 */
@Component
public class RunProcessor {

    private static final Logger log = LoggerFactory.getLogger(RunProcessor.class);

    private final RunRepository runs;
    private final RunEventHub hub;
    private final ReportSubmissionService reports;

    public RunProcessor(RunRepository runs, RunEventHub hub, ReportSubmissionService reports) {
        this.runs = runs;
        this.hub = hub;
        this.reports = reports;
    }

    public void process(UUID runId, Callable<Iterator<RunResult>> source) {
        try {
            RunEntity run = runs.findById(runId).orElseThrow();
            String error = null;
            try {
                Iterator<RunResult> results = source.call();
                while (results.hasNext()) {
                    onResult(run, results.next());
                }
            } catch (StatusRuntimeException e) {
                error = describe(e);
                log.warn("Run {} failed: {}", runId, error);
            } catch (Exception e) {
                error = "Unexpected error while running";
                log.error("Run {} failed", runId, e);
            }

            run.finish(error);
            runs.save(run);
            if (error != null) {
                // not named "error": that name collides with EventSource's own connection-error event
                hub.publish(runId, "failure", Map.of("message", error));
            }
            // Results are complete here: the user can already see them.
            hub.publish(runId, "completed", RunStatusView.from(run, null));

            submitReport(run);
        } catch (Exception e) {
            log.error("Run {} could not be processed", runId, e);
        } finally {
            hub.close(runId);
        }
    }

    private void onResult(RunEntity run, RunResult result) {
        boolean success = result.getStatus() == ResultStatus.SUCCESS && result.getHttpStatus() < 400;
        run.recordResult(success, result.getDurationMs());
        runs.save(run);
        hub.publish(run.getId(), "result", RunResultView.from(result));
    }

    private void submitReport(RunEntity run) {
        try {
            ReportSubmissionEntity submission = reports.createAndAttempt(run);
            hub.publish(run.getId(), "report", ReportView.fromSubmission(submission));
        } catch (Exception e) {
            log.error("Report for run {} could not be prepared", run.getId(), e);
        }
    }

    private static String describe(StatusRuntimeException e) {
        return switch (e.getStatus().getCode()) {
            case UNAVAILABLE -> "Runner Service unavailable";
            case DEADLINE_EXCEEDED -> "Runner Service deadline exceeded";
            case INVALID_ARGUMENT -> "Runner rejected the request: " + e.getStatus().getDescription();
            case NOT_FOUND -> "Runner could not find the requested resource";
            default -> "Runner error (" + e.getStatus().getCode() + ")";
        };
    }
}
