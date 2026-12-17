package com.apiforge.runner.grpc;

import com.apiforge.runner.config.RunnerProperties;
import io.grpc.Server;
import io.grpc.ServerBuilder;
import io.grpc.protobuf.services.ProtoReflectionService;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

/** Starts the grpc-java server (port 9090) with the Spring application and stops it on shutdown. */
@Component
public class GrpcServerLifecycle {

    private static final Logger log = LoggerFactory.getLogger(GrpcServerLifecycle.class);

    private final RunnerGrpcService service;
    private final int port;
    private Server server;

    public GrpcServerLifecycle(RunnerGrpcService service, RunnerProperties props) {
        this.service = service;
        this.port = props.getGrpc().getPort();
    }

    @PostConstruct
    void start() throws IOException {
        server = ServerBuilder.forPort(port)
                .addService(service)
                .addService(ProtoReflectionService.newInstance()) // lets grpcurl list services
                .build()
                .start();
        log.info("gRPC server started on port {}", port);
    }

    @PreDestroy
    void stop() throws InterruptedException {
        if (server != null) {
            server.shutdown();
            if (!server.awaitTermination(5, TimeUnit.SECONDS)) {
                server.shutdownNow();
            }
        }
    }
}
