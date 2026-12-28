package com.ravi.incidentcopilot.ops;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class OpsApplication {
    @org.springframework.context.annotation.Bean
    com.ravi.incidentcopilot.contracts.ServiceRegistry registry(com.fasterxml.jackson.databind.ObjectMapper json,
            @org.springframework.beans.factory.annotation.Value("${SERVICE_REGISTRY:}") String config) throws java.io.IOException {
        return new com.ravi.incidentcopilot.contracts.ServiceRegistry(json, config);
    }

    public static void main(String[] args) {
        SpringApplication.run(OpsApplication.class, args);
    }
}
