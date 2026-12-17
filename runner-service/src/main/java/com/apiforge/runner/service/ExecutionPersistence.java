package com.apiforge.runner.service;

import com.apiforge.runner.domain.ExecutionEntity;
import com.apiforge.runner.domain.ExecutionRepository;
import com.apiforge.runner.domain.ResultEntity;
import com.apiforge.runner.domain.ResultRepository;
import com.apiforge.runner.grpc.Header;
import com.apiforge.runner.grpc.RunResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.stream.Collectors;

/** Stores executions and their results in the Runner database. */
@Service
public class ExecutionPersistence {

    private final ExecutionRepository executions;
    private final ResultRepository results;

    public ExecutionPersistence(ExecutionRepository executions, ResultRepository results) {
        this.executions = executions;
        this.results = results;
    }

    @Transactional
    public void startExecution(String executionId, String collectionId, int total) {
        executions.findById(executionId).ifPresentOrElse(
                e -> {
                    e.restart(collectionId, total);
                    executions.save(e);
                },
                () -> executions.save(new ExecutionEntity(executionId, collectionId, total)));
    }

    @Transactional
    public void saveResult(RunResult r) {
        String headers = r.getResponseHeadersList().stream()
                .map((Header h) -> h.getName() + ": " + h.getValue())
                .collect(Collectors.joining("\n"));
        results.save(new ResultEntity(
                r.getExecutionId(), r.getIndex(), r.getRequestId(), r.getRequestName(),
                r.getStatus().name(), r.getHttpStatus(), r.getDurationMs(), r.getResponseSizeBytes(),
                headers, r.getResponseBodyPreview(), r.getErrorMessage()));
    }

    @Transactional
    public void completeExecution(String executionId, String status) {
        executions.findById(executionId).ifPresent(e -> {
            e.complete(status);
            executions.save(e);
        });
    }
}
