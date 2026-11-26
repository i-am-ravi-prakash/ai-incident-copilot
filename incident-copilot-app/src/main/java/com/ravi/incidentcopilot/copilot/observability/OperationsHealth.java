package com.ravi.incidentcopilot.copilot.observability;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
class OperationsHealth implements HealthIndicator {
    private final RestClient ops;

    OperationsHealth(@Value("${OPS_MCP_URL:http://127.0.0.1:8081}") String server) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(1));
        factory.setReadTimeout(Duration.ofSeconds(1));
        this.ops = RestClient.builder().baseUrl(server).requestFactory(factory).build();
    }

    @Override
    public Health health() {
        try {
            var response = ops.get().uri("/actuator/health").retrieve().body(JsonNode.class);
            return response != null && "UP".equals(response.path("status").asText())
                    ? Health.up().build() : Health.down().build();
        } catch (RuntimeException unavailable) {
            return Health.down().build();
        }
    }
}
