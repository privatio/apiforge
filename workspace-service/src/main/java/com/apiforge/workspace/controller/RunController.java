package com.apiforge.workspace.controller;

import com.apiforge.workspace.dto.Dtos.RunCreated;
import com.apiforge.workspace.dto.Dtos.RunInput;
import com.apiforge.workspace.dto.Dtos.RunStatusView;
import com.apiforge.workspace.service.RunService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.net.URI;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Runs", description = "Execution of requests and collections")
public class RunController {

    private final RunService service;

    public RunController(RunService service) {
        this.service = service;
    }

    @PostMapping("/collections/{id}/runs")
    @Operation(summary = "Run a collection (202, 400, 404). Follow the results with GET /runs/{runId}/events")
    public ResponseEntity<RunCreated> runCollection(@PathVariable UUID id,
                                                    @RequestBody(required = false) RunInput input) {
        RunCreated created = service.startCollection(id, input == null ? null : input.environmentId());
        return ResponseEntity.accepted().location(URI.create("/api/v1/runs/" + created.runId())).body(created);
    }

    @PostMapping("/collections/{id}/requests/{rid}/runs")
    @Operation(summary = "Run a single saved request (202, 400, 404)")
    public ResponseEntity<RunCreated> runRequest(@PathVariable UUID id, @PathVariable UUID rid,
                                                 @RequestBody(required = false) RunInput input) {
        RunCreated created = service.startRequest(id, rid, input == null ? null : input.environmentId());
        return ResponseEntity.accepted().location(URI.create("/api/v1/runs/" + created.runId())).body(created);
    }

    @GetMapping("/runs/{runId}")
    @Operation(summary = "State of an execution (200, 404)")
    public RunStatusView status(@PathVariable UUID runId) {
        return service.getStatus(runId);
    }

    @GetMapping(value = "/runs/{runId}/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "Results as Server-Sent Events: result, failure, completed, report (200, 404)")
    public SseEmitter events(@PathVariable UUID runId) {
        return service.subscribe(runId);
    }
}
