package com.apiforge.gateway;

import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Routing, SSE pass-through and CORS, against a fake Workspace Service. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class GatewayRoutingIT {

    static final MockWebServer workspace = new MockWebServer();

    static {
        try {
            workspace.start();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) {
        registry.add("WORKSPACE_SERVICE_URL", () -> "http://localhost:" + workspace.getPort());
        registry.add("CORS_ALLOWED_ORIGINS", () -> "http://localhost:3000");
    }

    @AfterAll
    static void stop() throws IOException {
        workspace.shutdown();
    }

    @Autowired
    WebTestClient client;

    @Test
    void apiRequests_areForwardedToTheWorkspaceService() throws Exception {
        workspace.enqueue(new MockResponse().setHeader("Content-Type", "application/json").setBody("[]"));

        client.get().uri("/api/v1/collections").exchange()
                .expectStatus().isOk()
                .expectBody(String.class).isEqualTo("[]");

        RecordedRequest forwarded = workspace.takeRequest(5, TimeUnit.SECONDS);
        assertEquals("/api/v1/collections", forwarded.getPath());
    }

    @Test
    void workspaceErrorStatus_isPassedThrough() {
        workspace.enqueue(new MockResponse().setResponseCode(404)
                .setHeader("Content-Type", "application/json").setBody("{\"status\":404}"));

        client.get().uri("/api/v1/collections/00000000-0000-0000-0000-000000000000").exchange()
                .expectStatus().isNotFound();
    }

    @Test
    void sseStream_isPassedThroughAsEventStream() {
        workspace.enqueue(new MockResponse().setHeader("Content-Type", "text/event-stream")
                .setBody("event: result\ndata: {\"index\":0}\n\n"));

        client.get().uri("/api/v1/runs/abc/events").accept(MediaType.TEXT_EVENT_STREAM).exchange()
                .expectStatus().isOk()
                .expectHeader().contentTypeCompatibleWith(MediaType.TEXT_EVENT_STREAM)
                .expectBody(String.class).value(body -> {
                    if (!body.contains("event: result")) {
                        throw new AssertionError("SSE body not relayed: " + body);
                    }
                });
    }

    @Test
    void preflight_fromAllowedOrigin_isAnsweredByTheGateway() {
        client.options().uri("/api/v1/collections")
                .header(HttpHeaders.ORIGIN, "http://localhost:3000")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "content-type")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:3000");
    }

    @Test
    void preflight_fromUnknownOrigin_isRejected() {
        client.options().uri("/api/v1/collections")
                .header(HttpHeaders.ORIGIN, "http://evil.example")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void unknownPath_isNotRouted() {
        client.get().uri("/not-an-api").exchange().expectStatus().isNotFound();
    }

    @Test
    void healthEndpoint_isExposed() {
        client.get().uri("/actuator/health").exchange().expectStatus().isOk();
    }
}
