package com.apiforge.runner.exec;

import com.apiforge.runner.config.RunnerProperties;
import com.apiforge.runner.grpc.Header;
import com.apiforge.runner.grpc.RequestKind;
import com.apiforge.runner.grpc.RequestSpec;
import com.apiforge.runner.grpc.ResultStatus;
import com.apiforge.runner.grpc.RunResult;
import com.apiforge.runner.security.BlockedDestinationException;
import com.apiforge.runner.security.SsrfGuard;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;
import java.util.Set;

/** Executes one REST or SOAP request against a target API and builds the RunResult. */
@Component
public class RequestExecutor {

    private static final Logger log = LoggerFactory.getLogger(RequestExecutor.class);

    /** Headers the JDK HttpClient refuses to set. */
    private static final Set<String> RESTRICTED_HEADERS =
            Set.of("connection", "content-length", "expect", "host", "upgrade");

    private final HttpClient client;
    private final SsrfGuard guard;
    private final RunnerProperties.Http cfg;

    public RequestExecutor(RunnerProperties props, SsrfGuard guard) {
        this.guard = guard;
        this.cfg = props.getHttp();
        this.client = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NEVER) // a redirect must not bypass the SSRF guard
                .connectTimeout(Duration.ofMillis(cfg.getTimeoutMs()))
                .build();
    }

    public RunResult execute(String executionId, RequestSpec spec, int index, int total) {
        RunResult.Builder out = RunResult.newBuilder()
                .setExecutionId(executionId)
                .setRequestId(spec.getRequestId())
                .setRequestName(spec.getName())
                .setIndex(index)
                .setTotal(total)
                .setLast(index == total - 1);

        long start = System.nanoTime();
        try {
            URI uri = URI.create(spec.getUrl());
            guard.check(uri);

            HttpResponse<InputStream> response = client.send(buildRequest(spec, uri),
                    HttpResponse.BodyHandlers.ofInputStream());
            byte[] body = readBounded(response.body());

            out.setStatus(ResultStatus.SUCCESS)
                    .setHttpStatus(response.statusCode())
                    .setResponseSizeBytes(body.length)
                    .setResponseBodyPreview(preview(body));
            response.headers().map().forEach((name, values) ->
                    out.addResponseHeaders(Header.newBuilder()
                            .setName(name).setValue(String.join(", ", values)).build()));
        } catch (BlockedDestinationException e) {
            out.setStatus(ResultStatus.BLOCKED).setErrorMessage(e.getMessage());
        } catch (HttpTimeoutException e) {
            out.setStatus(ResultStatus.TIMEOUT).setErrorMessage("Timeout exceeded");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            out.setStatus(ResultStatus.FAILED).setErrorMessage("Execution interrupted");
        } catch (IOException e) {
            out.setStatus(ResultStatus.FAILED)
                    .setErrorMessage("Connection error: " + e.getClass().getSimpleName());
        } catch (IllegalArgumentException e) {
            out.setStatus(ResultStatus.FAILED).setErrorMessage("Invalid request: " + e.getMessage());
        }
        out.setDurationMs(Duration.ofNanos(System.nanoTime() - start).toMillis());
        log.info("Executed {} {} -> {} in {} ms", spec.getMethod(), spec.getName(),
                out.getStatus(), out.getDurationMs());
        return out.build();
    }

    private HttpRequest buildRequest(RequestSpec spec, URI uri) {
        boolean soap = spec.getKind() == RequestKind.SOAP;
        String method = spec.getMethod().isBlank()
                ? (soap ? "POST" : "GET")
                : spec.getMethod().toUpperCase(Locale.ROOT);

        int timeout = spec.getTimeoutMs() > 0
                ? Math.min(spec.getTimeoutMs(), cfg.getMaxTimeoutMs())
                : cfg.getTimeoutMs();

        HttpRequest.Builder req = HttpRequest.newBuilder(uri).timeout(Duration.ofMillis(timeout));

        boolean hasContentType = false;
        for (Header h : spec.getHeadersList()) {
            String name = h.getName().trim();
            if (name.isEmpty() || RESTRICTED_HEADERS.contains(name.toLowerCase(Locale.ROOT))) {
                continue;
            }
            if (name.equalsIgnoreCase("content-type")) {
                hasContentType = true;
            }
            req.header(name, h.getValue());
        }
        if (soap) {
            if (!hasContentType) {
                req.header("Content-Type", "text/xml; charset=utf-8");
            }
            if (!spec.getSoapAction().isBlank()) {
                req.header("SOAPAction", spec.getSoapAction());
            }
        }

        HttpRequest.BodyPublisher publisher = spec.getBody().isEmpty()
                ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(spec.getBody());
        return req.method(method, publisher).build();
    }

    private byte[] readBounded(InputStream in) throws IOException {
        try (in) {
            int max = cfg.getMaxBodyBytes();
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            int n;
            while (buf.size() < max && (n = in.read(chunk, 0, Math.min(chunk.length, max - buf.size()))) != -1) {
                buf.write(chunk, 0, n);
            }
            return buf.toByteArray();
        }
    }

    private String preview(byte[] body) {
        String s = new String(body, StandardCharsets.UTF_8);
        int max = cfg.getPreviewChars();
        return s.length() <= max ? s : s.substring(0, max);
    }
}
