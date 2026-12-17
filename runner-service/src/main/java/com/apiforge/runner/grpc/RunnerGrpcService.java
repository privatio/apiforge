package com.apiforge.runner.grpc;

import com.apiforge.runner.config.RunnerProperties;
import com.apiforge.runner.exec.RequestExecutor;
import com.apiforge.runner.service.ExecutionPersistence;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.stub.ServerCallStreamObserver;
import io.grpc.stub.StreamObserver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * gRPC implementation of runner.v1.RunnerService.
 * Target-side problems (timeouts, refused connections, blocked destinations) are reported
 * as results, not as gRPC errors. gRPC statuses are reserved for malformed calls
 * (INVALID_ARGUMENT) and unexpected failures (INTERNAL).
 */
@Component
public class RunnerGrpcService extends RunnerServiceGrpc.RunnerServiceImplBase {

    private static final Logger log = LoggerFactory.getLogger(RunnerGrpcService.class);
    private static final Set<String> METHODS =
            Set.of("GET", "POST", "PUT", "PATCH", "DELETE", "HEAD", "OPTIONS");

    private final RequestExecutor executor;
    private final ExecutionPersistence persistence;
    private final int maxRequests;

    @Autowired
    public RunnerGrpcService(RequestExecutor executor, ExecutionPersistence persistence,
                             RunnerProperties props) {
        this(executor, persistence, props.getMaxRequestsPerCollection());
    }

    public RunnerGrpcService(RequestExecutor executor, ExecutionPersistence persistence, int maxRequests) {
        this.executor = executor;
        this.persistence = persistence;
        this.maxRequests = maxRequests;
    }

    @Override
    public void runRequest(RunRequestMessage request, StreamObserver<RunResult> observer) {
        try {
            requireExecutionId(request.getExecutionId());
            if (!request.hasRequest()) {
                throw invalid("request is required");
            }
            validate(request.getRequest());

            String id = request.getExecutionId();
            persistence.startExecution(id, "", 1);
            RunResult result = executor.execute(id, request.getRequest(), 0, 1);
            persistence.saveResult(result);
            persistence.completeExecution(id, "COMPLETED");

            observer.onNext(result);
            observer.onCompleted();
        } catch (StatusRuntimeException e) {
            observer.onError(e);
        } catch (Exception e) {
            log.error("RunRequest failed", e);
            observer.onError(Status.INTERNAL.withDescription("Internal error").asRuntimeException());
        }
    }

    @Override
    public void runCollection(RunCollectionMessage request, StreamObserver<RunResult> observer) {
        try {
            requireExecutionId(request.getExecutionId());
            List<RequestSpec> specs = request.getRequestsList();
            if (specs.isEmpty()) {
                throw invalid("requests must not be empty");
            }
            if (specs.size() > maxRequests) {
                throw invalid("too many requests (max " + maxRequests + ")");
            }
            specs.forEach(this::validate);

            ServerCallStreamObserver<RunResult> call =
                    observer instanceof ServerCallStreamObserver<RunResult> s ? s : null;

            String id = request.getExecutionId();
            persistence.startExecution(id, request.getCollectionId(), specs.size());

            for (int i = 0; i < specs.size(); i++) {
                if (call != null && call.isCancelled()) {
                    // client cancelled or its deadline expired: stop executing
                    persistence.completeExecution(id, "CANCELLED");
                    log.info("Execution {} cancelled by client after {} requests", id, i);
                    return;
                }
                RunResult result = executor.execute(id, specs.get(i), i, specs.size());
                persistence.saveResult(result);
                observer.onNext(result); // streamed as soon as it is available
            }
            persistence.completeExecution(id, "COMPLETED");
            observer.onCompleted();
        } catch (StatusRuntimeException e) {
            observer.onError(e);
        } catch (Exception e) {
            log.error("RunCollection failed", e);
            observer.onError(Status.INTERNAL.withDescription("Internal error").asRuntimeException());
        }
    }

    private void requireExecutionId(String executionId) {
        if (executionId == null || executionId.isBlank() || executionId.length() > 100) {
            throw invalid("execution_id is required (max 100 chars)");
        }
    }

    private void validate(RequestSpec spec) {
        if (spec.getUrl().isBlank()) {
            throw invalid("url is required");
        }
        try {
            URI uri = URI.create(spec.getUrl());
            String scheme = uri.getScheme();
            if (scheme == null || !(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))
                    || uri.getHost() == null) {
                throw invalid("url must be an absolute http(s) URL");
            }
        } catch (IllegalArgumentException e) {
            throw invalid("malformed url");
        }
        if (!spec.getMethod().isBlank() && !METHODS.contains(spec.getMethod().toUpperCase(Locale.ROOT))) {
            throw invalid("unsupported method: " + spec.getMethod());
        }
        if (spec.getKind() == RequestKind.UNRECOGNIZED) {
            throw invalid("unknown request kind");
        }
    }

    private static StatusRuntimeException invalid(String message) {
        return Status.INVALID_ARGUMENT.withDescription(message).asRuntimeException();
    }
}
