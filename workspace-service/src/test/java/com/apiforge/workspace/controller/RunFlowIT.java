package com.apiforge.workspace.controller;

import com.apiforge.runner.grpc.ResultStatus;
import com.apiforge.runner.grpc.RunCollectionMessage;
import com.apiforge.runner.grpc.RunResult;
import com.apiforge.workspace.report.ResilientReportGateway;
import com.apiforge.workspace.report.SubmitResult;
import com.apiforge.workspace.runner.RunnerGateway;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.grpc.Status;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end flow inside the Workspace Service with the Runner (gRPC) and the Report
 * Service (SOAP) replaced by mocks.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RunFlowIT {

    @Autowired
    MockMvc mvc;
    @Autowired
    ObjectMapper om;

    @MockBean
    RunnerGateway runner;
    @MockBean
    ResilientReportGateway reportGateway;

    private String post(String url, String json) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(json))
                .andReturn().getResponse().getContentAsString();
    }

    private String collectionWithRequests(String... urls) throws Exception {
        String cid = om.readTree(post("/api/v1/collections", "{\"name\":\"flow-" + UUID.randomUUID() + "\"}"))
                .get("id").asText();
        int i = 0;
        for (String url : urls) {
            post("/api/v1/collections/" + cid + "/requests",
                    "{\"name\":\"r" + (++i) + "\",\"type\":\"REST\",\"method\":\"GET\",\"url\":\"" + url + "\"}");
        }
        return cid;
    }

    private static RunResult result(String executionId, int index, int total, int httpStatus) {
        return RunResult.newBuilder().setExecutionId(executionId).setRequestId("r" + index)
                .setRequestName("r" + index).setStatus(ResultStatus.SUCCESS).setHttpStatus(httpStatus)
                .setDurationMs(10).setIndex(index).setTotal(total).setLast(index == total - 1).build();
    }

    @Test
    void collectionRun_streamsResults_thenArchivesReport() throws Exception {
        String cid = collectionWithRequests("http://sandbox/ok", "http://sandbox/fail");

        when(runner.runCollection(any())).thenAnswer(inv -> {
            RunCollectionMessage m = inv.getArgument(0);
            List<RunResult> results = new ArrayList<>();
            results.add(result(m.getExecutionId(), 0, 2, 200));
            results.add(result(m.getExecutionId(), 1, 2, 500));
            return results.iterator();
        });
        when(reportGateway.submit(any())).thenReturn(SubmitResult.SUBMITTED);

        String created = post("/api/v1/collections/" + cid + "/runs", "");
        String runId = om.readTree(created).get("runId").asText();

        await().atMost(10, TimeUnit.SECONDS).untilAsserted(() ->
                mvc.perform(get("/api/v1/runs/" + runId))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.status").value("COMPLETED"))
                        .andExpect(jsonPath("$.completed").value(2))
                        .andExpect(jsonPath("$.successCount").value(1))
                        .andExpect(jsonPath("$.failureCount").value(1))
                        .andExpect(jsonPath("$.reportStatus").value("SUBMITTED")));
    }

    @Test
    void runnerUnavailable_runFails_butReportIsKeptPending() throws Exception {
        String cid = collectionWithRequests("http://sandbox/ok");

        when(runner.runCollection(any())).thenThrow(Status.UNAVAILABLE.asRuntimeException());
        when(reportGateway.submit(any())).thenReturn(SubmitResult.UNAVAILABLE);

        String runId = om.readTree(post("/api/v1/collections/" + cid + "/runs", "")).get("runId").asText();

        await().atMost(10, TimeUnit.SECONDS).untilAsserted(() ->
                mvc.perform(get("/api/v1/runs/" + runId))
                        .andExpect(jsonPath("$.status").value("FAILED"))
                        .andExpect(jsonPath("$.error").value("Runner Service unavailable"))
                        .andExpect(jsonPath("$.reportStatus").value("PENDING")));
    }

    @Test
    void reportServiceDown_resultsRemainAvailable_reportPending() throws Exception {
        String cid = collectionWithRequests("http://sandbox/ok");

        when(runner.runCollection(any())).thenAnswer(inv -> {
            RunCollectionMessage m = inv.getArgument(0);
            return List.of(result(m.getExecutionId(), 0, 1, 200)).iterator();
        });
        when(reportGateway.submit(any())).thenReturn(SubmitResult.UNAVAILABLE);

        String runId = om.readTree(post("/api/v1/collections/" + cid + "/runs", "")).get("runId").asText();

        await().atMost(10, TimeUnit.SECONDS).untilAsserted(() ->
                mvc.perform(get("/api/v1/runs/" + runId))
                        .andExpect(jsonPath("$.status").value("COMPLETED"))
                        .andExpect(jsonPath("$.successCount").value(1))
                        .andExpect(jsonPath("$.reportStatus").value("PENDING")));

        mvc.perform(get("/api/v1/reports/" + runId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.submissionStatus").value("PENDING"));
    }

    @Test
    void unresolvedVariable_returns400_andEmptyCollection_returns400() throws Exception {
        String withVariable = collectionWithRequests("{{baseUrl}}/ok");
        mvc.perform(post("/api/v1/collections/" + withVariable + "/runs"))
                .andExpect(status().isBadRequest());

        String empty = collectionWithRequests();
        mvc.perform(post("/api/v1/collections/" + empty + "/runs")).andExpect(status().isBadRequest());
    }

    @Test
    void environmentVariablesAreResolved() throws Exception {
        String cid = collectionWithRequests("{{baseUrl}}/ok");
        String envName = "env-" + UUID.randomUUID();
        String envId = om.readTree(post("/api/v1/environments",
                "{\"name\":\"" + envName + "\",\"variables\":{\"baseUrl\":\"http://sandbox\"}}")).get("id").asText();

        when(runner.runCollection(any())).thenAnswer(inv -> {
            RunCollectionMessage m = inv.getArgument(0);
            org.junit.jupiter.api.Assertions.assertEquals("http://sandbox/ok", m.getRequests(0).getUrl());
            return List.of(result(m.getExecutionId(), 0, 1, 200)).iterator();
        });
        when(reportGateway.submit(any())).thenReturn(SubmitResult.SUBMITTED);

        String runId = om.readTree(post("/api/v1/collections/" + cid + "/runs",
                "{\"environmentId\":\"" + envId + "\"}")).get("runId").asText();

        await().atMost(10, TimeUnit.SECONDS).untilAsserted(() ->
                mvc.perform(get("/api/v1/runs/" + runId))
                        .andExpect(jsonPath("$.status").value("COMPLETED")));
    }

    @Test
    void unknownRun_returns404() throws Exception {
        mvc.perform(get("/api/v1/runs/" + UUID.randomUUID())).andExpect(status().isNotFound());
    }
}
