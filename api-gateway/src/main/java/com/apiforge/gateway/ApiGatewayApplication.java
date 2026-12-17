package com.apiforge.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Single entry point of the platform: routes /api/** to the Workspace Service and handles CORS.
 * Optional JWT authentication (bonus) would be added here as a GlobalFilter.
 */
@SpringBootApplication
public class ApiGatewayApplication {
    public static void main(String[] args) {
        SpringApplication.run(ApiGatewayApplication.class, args);
    }
}
