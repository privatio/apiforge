package com.apiforge.runner.exec;

import com.apiforge.runner.config.RunnerProperties;
import com.apiforge.runner.grpc.Header;
import com.apiforge.runner.grpc.RequestKind;
import com.apiforge.runner.grpc.RequestSpec;
import com.apiforge.runner.grpc.ResultStatus;
import com.apiforge.runner.grpc.RunResult;
import com.apiforge.runner.security.SsrfGuard;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RequestExecutorTest {

    static HttpServer server;
    static int port;
    static RequestExecutor executor;

    @BeforeAll
    static void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/ok", ex -> {
            byte[] body = "hello".getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().add("X-Test", "yes");
            ex.sendResponseHeaders(200, body.length);
            ex.getResponseBody().write(body);
            ex.close();
        });
        server.createContext("/echo-soap-action", ex -> {
            String action = ex.getRequestHeaders().getFirst("SOAPAction");
            byte[] body = String.valueOf(action).getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(200, body.length);
            ex.getResponseBody().write(body);
            ex.close();
        });
        server.createContext("/slow", ex -> {
            try {
                Thread.sleep(1500);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
            ex.sendResponseHeaders(200, -1);
            ex.close();
        });
        server.start();
        port = server.getAddress().getPort();

        RunnerProperties props = new RunnerProperties();
        executor = new RequestExecutor(props, new SsrfGuard(Set.of("127.0.0.1")));
    }

    @AfterAll
    static void stop() {
        server.stop(0);
    }

    private RequestSpec.Builder spec(String path) {
        return RequestSpec.newBuilder()
                .setRequestId("r1").setName("test").setKind(RequestKind.REST).setMethod("GET")
                .setUrl("http://127.0.0.1:" + port + path);
    }

    @Test
    void success_collectsStatusSizeHeadersAndBody() {
        RunResult r = executor.execute("e1", spec("/ok").build(), 0, 1);
        assertEquals(ResultStatus.SUCCESS, r.getStatus());
        assertEquals(200, r.getHttpStatus());
        assertEquals(5, r.getResponseSizeBytes());
        assertEquals("hello", r.getResponseBodyPreview());
        assertTrue(r.getResponseHeadersList().stream()
                .anyMatch((Header h) -> h.getName().equalsIgnoreCase("x-test") && h.getValue().equals("yes")));
        assertTrue(r.getLast());
    }

    @Test
    void notFound_isStillASuccessfulExecution() {
        RunResult r = executor.execute("e1", spec("/missing").build(), 0, 1);
        assertEquals(ResultStatus.SUCCESS, r.getStatus());
        assertEquals(404, r.getHttpStatus());
    }

    @Test
    void timeout_isReportedAsTimeout() {
        RunResult r = executor.execute("e1", spec("/slow").setTimeoutMs(300).build(), 0, 1);
        assertEquals(ResultStatus.TIMEOUT, r.getStatus());
    }

    @Test
    void connectionRefused_isReportedAsFailed() throws IOException {
        int closedPort;
        try (ServerSocket s = new ServerSocket(0, 0, InetAddress.getLoopbackAddress())) {
            closedPort = s.getLocalPort();
        }
        RequestSpec spec = spec("/").setUrl("http://127.0.0.1:" + closedPort + "/").build();
        RunResult r = executor.execute("e1", spec, 0, 1);
        assertEquals(ResultStatus.FAILED, r.getStatus());
    }

    @Test
    void localTarget_isBlockedWhenNotAllowListed() {
        RequestExecutor strict = new RequestExecutor(new RunnerProperties(), new SsrfGuard(Set.of()));
        RunResult r = strict.execute("e1", spec("/ok").build(), 0, 1);
        assertEquals(ResultStatus.BLOCKED, r.getStatus());
    }

    @Test
    void soap_sendsSoapActionHeader() {
        RequestSpec spec = spec("/echo-soap-action").setKind(RequestKind.SOAP).setMethod("POST")
                .setSoapAction("urn:test").setBody("<x/>").build();
        RunResult r = executor.execute("e1", spec, 0, 1);
        assertEquals("urn:test", r.getResponseBodyPreview());
    }

    @Test
    void lastFlag_onlyOnFinalIndex() {
        assertEquals(false, executor.execute("e1", spec("/ok").build(), 0, 3).getLast());
        assertEquals(true, executor.execute("e1", spec("/ok").build(), 2, 3).getLast());
    }
}
