package com.ravi.incidentcopilot.ops;

import static io.modelcontextprotocol.spec.McpSchema.*;

import com.fasterxml.jackson.databind.JsonNode;
import io.modelcontextprotocol.server.McpServerFeatures.SyncPromptSpecification;
import io.modelcontextprotocol.server.McpServerFeatures.SyncResourceSpecification;
import io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration(proxyBeanMethods = false)
class OpsTools {
    private final RestClient telemetry;

    OpsTools(@Value("${SIMULATOR_URL:http://127.0.0.1:8082}") String simulator,
             @Value("${SIMULATOR_TELEMETRY_TOKEN}") String token) {
        if (token.length() < 32) {
            throw new IllegalArgumentException("Configure a simulator telemetry token of at least 32 characters");
        }
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(2));
        factory.setReadTimeout(Duration.ofSeconds(4));
        telemetry = RestClient.builder().requestFactory(factory).baseUrl(simulator)
                .defaultHeader("Authorization", "Bearer " + token).build();
    }

    @Bean
    HealthIndicator simulatorHealth() {
        return () -> {
            try {
                var status = telemetry.get().uri("/actuator/health").retrieve().body(JsonNode.class);
                return status != null && "UP".equals(status.path("status").asText()) ? Health.up().build()
                        : Health.down().build();
            } catch (RuntimeException unavailable) {
                return Health.down().build();
            }
        };
    }

    @Bean
    List<SyncToolSpecification> operationalTools() {
        return List.of(tool("ops_search_logs", "logs", 100), tool("ops_get_consumer_lag", "lag", 20),
                tool("ops_get_database_metrics", "database", 20), tool("ops_get_downstream_metrics", "downstream", 20),
                tool("ops_get_recent_deployments", "deployments", 20),
                tool("ops_get_dead_letter_records", "dead-letters", 20));
    }

    private SyncToolSpecification tool(String name, String kind, int max) {
        var properties = Map.<String, Object>of(
                "service", Map.of("type", "string", "enum", List.of("payment-service")),
                "environment", Map.of("type", "string", "enum", List.of("local")),
                "from", Map.of("type", "string", "format", "date-time"),
                "to", Map.of("type", "string", "format", "date-time"),
                "limit", Map.of("type", "integer", "minimum", 1, "maximum", max));
        var required = List.of("service", "environment", "from", "to", "limit");
        var schema = new JsonSchema("object", properties, required, false, null, null);
        return SyncToolSpecification.builder().tool(Tool.builder().name(name)
                        .description("Read bounded local payment telemetry: " + kind).inputSchema(schema).build())
                .callHandler((exchange, request) -> invoke(kind, request.arguments(), max)).build();
    }

    private CallToolResult invoke(String kind, Map<String, Object> args, int max) {
        if (args == null || args.size() != 5 || !"payment-service".equals(args.get("service"))
                || !"local".equals(args.get("environment"))) {
            return error("INVALID_SCOPE_OR_ARGUMENTS");
        }
        Instant from;
        Instant to;
        int limit;
        try {
            from = Instant.parse((String) args.get("from"));
            to = Instant.parse((String) args.get("to"));
            limit = Integer.parseInt(args.get("limit").toString());
            if (!from.isBefore(to) || from.plusSeconds(86400).isBefore(to) || limit < 1 || limit > max) {
                return error("INVALID_TELEMETRY_WINDOW");
            }
        } catch (RuntimeException invalid) {
            return error("INVALID_ARGUMENTS");
        }
        try {
            JsonNode result = telemetry.get().uri(uri -> uri.path("/internal/v1/telemetry/{kind}")
                    .queryParam("service", "payment-service").queryParam("environment", "local")
                    .queryParam("from", from).queryParam("to", to).queryParam("limit", limit).build(kind))
                    .retrieve().body(JsonNode.class);
            if (result == null || result.toString().length() > 12000) {
                return error("TELEMETRY_RESULT_UNAVAILABLE");
            }
            return new CallToolResult(List.of(new TextContent(result.toString())), false);
        } catch (RuntimeException unavailable) {
            return error("TELEMETRY_UNAVAILABLE");
        }
    }

    private static CallToolResult error(String code) {
        return new CallToolResult(List.of(new TextContent(code)), true);
    }

    @Bean
    List<SyncResourceSpecification> operationalResources() {
        return List.of(resource("topology", "The payment-workers-v1 consumer processes payments.requested.v1; "
                        + "payment and control PostgreSQL pools are independent."),
                resource("config-reference", "Payment pool capacity is two. The gateway deadline is 200 ms. "
                        + "Configuration changes carry a monotonically increasing revision."));
    }

    private static SyncResourceSpecification resource(String name, String text) {
        String uri = "service://payment-service/" + name;
        return new SyncResourceSpecification(Resource.builder().name(name).uri(uri).mimeType("text/plain").build(),
                (exchange, request) -> new ReadResourceResult(List.of(new TextResourceContents(uri, "text/plain", text))));
    }

    @Bean
    List<SyncPromptSpecification> operationalPrompts() {
        var prompt = new Prompt("investigate-payment-incident", "Investigate using read-only evidence",
                List.of(new PromptArgument("summary", "Incident summary", true),
                        new PromptArgument("from", "Window start in UTC", true),
                        new PromptArgument("to", "Window end in UTC", true)));
        return List.of(new SyncPromptSpecification(prompt, (exchange, request) -> {
            var args = request.arguments();
            Object summary = args.get("summary");
            Instant from = Instant.parse((String) args.get("from"));
            Instant to = Instant.parse((String) args.get("to"));
            if (!(summary instanceof String text) || text.isBlank() || text.length() > 500
                    || args.size() != 3 || !from.isBefore(to) || from.plusSeconds(86400).isBefore(to)) {
                throw new IllegalArgumentException("Invalid incident prompt arguments");
            }
            var message = new PromptMessage(Role.USER,
                    new TextContent("Check the payment service between " + from + " and " + to + ". Incident: " + text));
            return new GetPromptResult("Read-only payment investigation", List.of(message));
        }));
    }
}
