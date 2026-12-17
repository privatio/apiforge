package com.apiforge.workspace.config;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class GrpcClientConfig {

    /** One shared channel to the Runner Service (connects lazily, reconnects automatically). */
    @Bean(destroyMethod = "shutdown")
    public ManagedChannel runnerChannel(@Value("${workspace.runner.host}") String host,
                                        @Value("${workspace.runner.port}") int port) {
        return ManagedChannelBuilder.forAddress(host, port).usePlaintext().build();
    }
}
