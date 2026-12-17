package com.apiforge.runner.grpc;

import com.apiforge.runner.config.RunnerProperties;
import com.apiforge.runner.exec.RequestExecutor;
import com.apiforge.runner.security.SsrfGuard;
import com.apiforge.runner.service.ExecutionPersistence;
import com.sun.net.httpserver.HttpServer;
import io.grpc.ManagedChannel;
import io.grpc.Server;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.inprocess.InProcessChannelBuilder;
import io.grpc.inprocess.InProcessServerBuilder;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/** Integration test of the gRPC contract using an in-process server. */
class RunnerGrpcServiceTest {

    static HttpServer target;
    static int targetPort;

    Server server;
    ManagedChannel channel;
    RunnerServiceGrpc.RunnerServiceBlockingStub stub;
    ExecutionPersistence persistence;

    @BeforeAll
    static void startTarget() throws IOException {
        target = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        target.createContext("/ok", ex -> {
            byte[] body = "ok".getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(200, body.length);
            ex.getResponseBody().write(body);
            ex.close();
        });
        target.start();
        targetPort = target.getAddress().getPort();
    }

    @AfterAll
    static void stopTarget() {
        target.stop(0);
    }

    @BeforeEach
    void setUp() throws IOException {
        persistence = mock(ExecutionPersistence.class);
        RequestExecutor executor = new RequestExecutor(new RunnerProperties(), new SsrfGuard(Set.of("127.0.0.1")));
        RunnerGrpcService service = new RunnerGrpcService(executor, persistence, 100);

        String name = InProcessServerBuilder.generateName();
        server = InProcessServerBuilder.forName(name).directExecutor().addService(service).build().start();
        channel = InProcessChannelBuilder.forName(name).directExecutor().build();
        stub = RunnerServiceGrpc.newBlockingStub(channel);
    }

    @AfterEach
    void tearDown() {
        channel.shutdownNow();
        server.shutdownNow();
    }

    private RequestSpec spec(String id, String path) {
        return RequestSpec.newBuilder().setRequestId(id).setName("req-" + id).setKind(RequestKind.REST)
                .setMethod("GET").setUrl("http://127.0.0.1:" + targetPort + path).build();
    }

    @Test
    void runRequest_unary_returnsResult() {
        RunResult r = stub.runRequest(RunRequestMessage.newBuilder()
                .setExecutionId("exec-1").setRequest(spec("1", "/ok")).build());

        assertEquals(ResultStatus.SUCCESS, r.getStatus());
        assertEquals(200, r.getHttpStatus());
        assertEquals("exec-1", r.getExecutionId());
        verify(persistence).saveResult(r);
        verify(persistence).completeExecution("exec-1", "COMPLETED");
    }

    @Test
    void runCollection_streamsOneResultPerRequest_lastFlagOnFinal() {
        RunCollectionMessage msg = RunCollectionMessage.newBuilder()
                .setExecutionId("exec-2").setCollectionId("col-1")
                .addRequests(spec("1", "/ok")).addRequests(spec("2", "/missing")).addRequests(spec("3", "/ok"))
                .build();

        Iterator<RunResult> it = stub.runCollection(msg);
        List<RunResult> results = new ArrayList<>();
        it.forEachRemaining(results::add);

        assertEquals(3, results.size());
        assertEquals(List.of(0, 1, 2), results.stream().map(RunResult::getIndex).toList());
        assertEquals(404, results.get(1).getHttpStatus());
        assertFalse(results.get(0).getLast());
        assertTrue(results.get(2).getLast());
        verify(persistence, times(3)).saveResult(org.mockito.ArgumentMatchers.any());
        verify(persistence).completeExecution("exec-2", "COMPLETED");
    }

    @Test
    void runCollection_emptyRequests_isInvalidArgument() {
        RunCollectionMessage msg = RunCollectionMessage.newBuilder().setExecutionId("exec-3").build();
        StatusRuntimeException e = assertThrows(StatusRuntimeException.class,
                () -> stub.runCollection(msg).hasNext());
        assertEquals(Status.Code.INVALID_ARGUMENT, e.getStatus().getCode());
    }

    @Test
    void runRequest_malformedUrl_isInvalidArgument() {
        RunRequestMessage msg = RunRequestMessage.newBuilder().setExecutionId("exec-4")
                .setRequest(RequestSpec.newBuilder().setUrl("not a url").build()).build();
        StatusRuntimeException e = assertThrows(StatusRuntimeException.class, () -> stub.runRequest(msg));
        assertEquals(Status.Code.INVALID_ARGUMENT, e.getStatus().getCode());
    }

    @Test
    void runRequest_missingExecutionId_isInvalidArgument() {
        RunRequestMessage msg = RunRequestMessage.newBuilder().setRequest(spec("1", "/ok")).build();
        StatusRuntimeException e = assertThrows(StatusRuntimeException.class, () -> stub.runRequest(msg));
        assertEquals(Status.Code.INVALID_ARGUMENT, e.getStatus().getCode());
    }
}
