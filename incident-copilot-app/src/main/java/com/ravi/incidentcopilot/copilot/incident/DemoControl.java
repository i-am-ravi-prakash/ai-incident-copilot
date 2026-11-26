package com.ravi.incidentcopilot.copilot.incident;

import com.ravi.incidentcopilot.copilot.agent.AgentModels;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/demo/scenarios")
class DemoControl {
    private static final Set<String> SCENARIOS = Set.of("healthy", "db-pool", "downstream-timeout", "poison-message");
    private final AgentModels models;
    private final RestClient simulator;
    private final boolean enabled;

    DemoControl(AgentModels models, @Value("${SIMULATOR_URL:http://127.0.0.1:8082}") String simulator,
                @Value("${SIMULATOR_CONTROL_TOKEN:}") String token) {
        this.models = models;
        enabled = token.length() >= 32;
        var http = new SimpleClientHttpRequestFactory();
        http.setConnectTimeout(Duration.ofSeconds(2));
        http.setReadTimeout(Duration.ofSeconds(4));
        this.simulator = RestClient.builder().baseUrl(simulator).requestFactory(http)
                .defaultHeader("Authorization", "Bearer " + token).build();
    }

    record Scenario(String name) {}

    @PostMapping
    Object set(@RequestBody Scenario request) {
        if (!"demo".equals(models.mode()) || !enabled) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Demo controls are unavailable");
        }
        if (request.name() == null || !SCENARIOS.contains(request.name())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown demo scenario");
        }
        return simulator.post().uri("/internal/v1/control/scenarios").body(Map.of("name", request.name()))
                .retrieve().body(com.fasterxml.jackson.databind.JsonNode.class);
    }
}
