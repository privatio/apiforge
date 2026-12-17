package com.apiforge.runner.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

@ConfigurationProperties(prefix = "runner")
public class RunnerProperties {

    private final Grpc grpc = new Grpc();
    private final Http http = new Http();
    private int maxRequestsPerCollection = 500;
    private List<String> allowedHosts = new ArrayList<>();

    public Grpc getGrpc() { return grpc; }
    public Http getHttp() { return http; }
    public int getMaxRequestsPerCollection() { return maxRequestsPerCollection; }
    public void setMaxRequestsPerCollection(int v) { this.maxRequestsPerCollection = v; }
    public List<String> getAllowedHosts() { return allowedHosts; }
    public void setAllowedHosts(List<String> allowedHosts) { this.allowedHosts = allowedHosts; }

    public static class Grpc {
        private int port = 9090;
        public int getPort() { return port; }
        public void setPort(int port) { this.port = port; }
    }

    public static class Http {
        private int timeoutMs = 10_000;
        private int maxTimeoutMs = 60_000;
        private int maxBodyBytes = 1_048_576;
        private int previewChars = 2000;

        public int getTimeoutMs() { return timeoutMs; }
        public void setTimeoutMs(int v) { this.timeoutMs = v; }
        public int getMaxTimeoutMs() { return maxTimeoutMs; }
        public void setMaxTimeoutMs(int v) { this.maxTimeoutMs = v; }
        public int getMaxBodyBytes() { return maxBodyBytes; }
        public void setMaxBodyBytes(int v) { this.maxBodyBytes = v; }
        public int getPreviewChars() { return previewChars; }
        public void setPreviewChars(int v) { this.previewChars = v; }
    }
}
