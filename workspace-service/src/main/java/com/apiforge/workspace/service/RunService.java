package com.apiforge.workspace.service;

import com.apiforge.runner.grpc.Header;
import com.apiforge.runner.grpc.RequestKind;
import com.apiforge.runner.grpc.RequestSpec;
import com.apiforge.runner.grpc.RunCollectionMessage;
import com.apiforge.runner.grpc.RunRequestMessage;
import com.apiforge.workspace.domain.CollectionEntity;
import com.apiforge.workspace.domain.CollectionRepository;
import com.apiforge.workspace.domain.EnvironmentRepository;
import com.apiforge.workspace.domain.RequestType;
import com.apiforge.workspace.domain.RunEntity;
import com.apiforge.workspace.domain.RunRepository;
import com.apiforge.workspace.domain.SavedRequestEntity;
import com.apiforge.workspace.domain.SavedRequestRepository;
import com.apiforge.workspace.dto.Dtos.RunCreated;
import com.apiforge.workspace.dto.Dtos.RunStatusView;
import com.apiforge.workspace.exception.BadRequestException;
import com.apiforge.workspace.exception.NotFoundException;
import com.apiforge.workspace.runner.RunnerGateway;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executor;

/** Prepares executions (variable resolution, gRPC messages) and launches them in the background. */
@Service
public class RunService {

    private final CollectionRepository collections;
    private final SavedRequestRepository requests;
    private final EnvironmentRepository environments;
    private final RunRepository runs;
    private final RunEventHub hub;
    private final RunProcessor processor;
    private final RunnerGateway runner;
    private final ReportSubmissionService reports;
    private final Executor executor;

    public RunService(CollectionRepository collections, SavedRequestRepository requests,
                      EnvironmentRepository environments, RunRepository runs, RunEventHub hub,
                      RunProcessor processor, RunnerGateway runner, ReportSubmissionService reports,
                      @Qualifier("runExecutor") Executor executor) {
        this.collections = collections;
        this.requests = requests;
        this.environments = environments;
        this.runs = runs;
        this.hub = hub;
        this.processor = processor;
        this.runner = runner;
        this.reports = reports;
        this.executor = executor;
    }

    /** F5: run a whole collection (gRPC server streaming). */
    public RunCreated startCollection(UUID collectionId, UUID environmentId) {
        CollectionEntity collection = findCollection(collectionId);
        List<SavedRequestEntity> saved = requests.findByCollectionIdOrderByPositionAsc(collectionId);
        if (saved.isEmpty()) {
            throw new BadRequestException("The collection has no requests to run");
        }
        Map<String, String> variables = variables(environmentId);
        Set<String> unresolved = new TreeSet<>();
        List<RequestSpec> specs = saved.stream().map(r -> toSpec(r, variables, unresolved)).toList();
        failIfUnresolved(unresolved);

        UUID runId = UUID.randomUUID();
        RunCollectionMessage message = RunCollectionMessage.newBuilder()
                .setExecutionId(runId.toString())
                .setCollectionId(collectionId.toString())
                .addAllRequests(specs)
                .build();
        return launch(runId, collection, environmentId, collection.getName(), specs.size(),
                () -> runner.runCollection(message));
    }

    /** F4: run a single saved request (gRPC unary). */
    public RunCreated startRequest(UUID collectionId, UUID requestId, UUID environmentId) {
        CollectionEntity collection = findCollection(collectionId);
        SavedRequestEntity saved = requests.findByIdAndCollectionId(requestId, collectionId)
                .orElseThrow(() -> new NotFoundException("Request not found: " + requestId));
        Map<String, String> variables = variables(environmentId);
        Set<String> unresolved = new TreeSet<>();
        RequestSpec spec = toSpec(saved, variables, unresolved);
        failIfUnresolved(unresolved);

        UUID runId = UUID.randomUUID();
        RunRequestMessage message = RunRequestMessage.newBuilder()
                .setExecutionId(runId.toString())
                .setRequest(spec)
                .build();
        Callable<Iterator<com.apiforge.runner.grpc.RunResult>> source =
                () -> Collections.singletonList(runner.runRequest(message)).iterator();
        return launch(runId, collection, environmentId, collection.getName() + " / " + saved.getName(), 1,
                source);
    }

    public RunStatusView getStatus(UUID runId) {
        RunEntity run = findRun(runId);
        return RunStatusView.from(run, reports.statusOf(runId.toString()).orElse(null));
    }

    /** SSE stream of a run. A run that is no longer in memory just gets its final state. */
    public SseEmitter subscribe(UUID runId) {
        RunEntity run = findRun(runId);
        if (hub.exists(runId)) {
            return hub.subscribe(runId);
        }
        SseEmitter emitter = new SseEmitter(0L);
        try {
            emitter.send(SseEmitter.event().name("completed")
                    .data(RunStatusView.from(run, reports.statusOf(runId.toString()).orElse(null)),
                            MediaType.APPLICATION_JSON));
        } catch (IOException ignored) {
            // client already gone
        }
        emitter.complete();
        return emitter;
    }

    // ---------------------------------------------------------------------------------

    private RunCreated launch(UUID runId, CollectionEntity collection, UUID environmentId, String campaignName,
                              int total, Callable<Iterator<com.apiforge.runner.grpc.RunResult>> source) {
        runs.save(new RunEntity(runId, collection.getId(), environmentId, campaignName, total));
        hub.open(runId);
        executor.execute(() -> processor.process(runId, source));
        return new RunCreated(runId, RunEntity.RUNNING, total, "/api/v1/runs/" + runId + "/events");
    }

    /** Builds the gRPC request: {{variables}} are resolved here, the Runner never sees environments. */
    private RequestSpec toSpec(SavedRequestEntity r, Map<String, String> vars, Set<String> unresolved) {
        RequestSpec.Builder spec = RequestSpec.newBuilder()
                .setRequestId(r.getId().toString())
                .setName(r.getName())
                .setKind(r.getType() == RequestType.SOAP ? RequestKind.SOAP : RequestKind.REST)
                .setMethod(r.getMethod())
                .setUrl(VariableResolver.resolve(r.getUrl(), vars, unresolved))
                .setTimeoutMs(r.getTimeoutMs() == null ? 0 : r.getTimeoutMs());
        r.getHeaders().forEach((name, value) -> spec.addHeaders(Header.newBuilder()
                .setName(name)
                .setValue(VariableResolver.resolve(value, vars, unresolved))
                .build()));
        if (r.getBody() != null) {
            spec.setBody(VariableResolver.resolve(r.getBody(), vars, unresolved));
        }
        if (r.getSoapAction() != null) {
            spec.setSoapAction(VariableResolver.resolve(r.getSoapAction(), vars, unresolved));
        }
        return spec.build();
    }

    private void failIfUnresolved(Set<String> unresolved) {
        if (!unresolved.isEmpty()) {
            throw new BadRequestException("Unresolved variables: " + String.join(", ", unresolved)
                    + " (select an environment that defines them)");
        }
    }

    private Map<String, String> variables(UUID environmentId) {
        if (environmentId == null) {
            return Map.of();
        }
        return environments.findById(environmentId)
                .orElseThrow(() -> new NotFoundException("Environment not found: " + environmentId))
                .getVariables();
    }

    private CollectionEntity findCollection(UUID id) {
        return collections.findById(id).orElseThrow(() -> new NotFoundException("Collection not found: " + id));
    }

    private RunEntity findRun(UUID id) {
        return runs.findById(id).orElseThrow(() -> new NotFoundException("Run not found: " + id));
    }
}
