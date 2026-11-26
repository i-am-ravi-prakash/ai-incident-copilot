package com.ravi.incidentcopilot.copilot.agent;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ravi.incidentcopilot.copilot.knowledge.KnowledgeStore;
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class AgentTools {
    static final String KNOWLEDGE = "search_knowledge";
    static final Map<String, String> OPERATIONS = Map.of(
            "ops_search_logs", "logs",
            "ops_get_consumer_lag", "lag",
            "ops_get_database_metrics", "database",
            "ops_get_downstream_metrics", "downstream",
            "ops_get_recent_deployments", "deployments",
            "ops_get_dead_letter_records", "dead-letters");
    private final KnowledgeStore knowledge;
    private final ObjectMapper json;
    private final String mcpUrl;
    private final String token;

    AgentTools(KnowledgeStore knowledge, ObjectMapper json,
               @Value("${OPS_MCP_URL:http://127.0.0.1:8081}") String url,
               @Value("${OPS_MCP_TOKEN}") String token) {
        this.knowledge = knowledge;
        this.json = json;
        if (token.length() < 32) {
            throw new IllegalArgumentException("Configure an MCP bearer token of at least 32 characters");
        }
        this.mcpUrl = url;
        this.token = token;
    }

    static List<ToolCallback> definitions() {
        var tools = new java.util.ArrayList<ToolCallback>();
        OPERATIONS.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(operation ->
                tools.add(definition(operation.getKey(), "Read payment telemetry for " + operation.getValue(),
                        """
                        {"type":"object","properties":{},"additionalProperties":false}
                        """)));
        tools.add(definition(KNOWLEDGE, "Retrieve reviewed knowledge relevant to a concise query",
                """
                {"type":"object","properties":{"query":{"type":"string","minLength":1,"maxLength":500}},
                 "required":["query"],"additionalProperties":false}
                """));
        return List.copyOf(tools);
    }

    private static ToolCallback definition(String name, String description, String schema) {
        return new ToolCallback() {
            @Override public ToolDefinition getToolDefinition() {
                return ToolDefinition.builder().name(name).description(description).inputSchema(schema).build();
            }

            @Override public String call(String input) {
                throw new IllegalStateException("Automatic tool execution is disabled");
            }
        };
    }

    public JsonNode invoke(String name, JsonNode args, Instant from, Instant to) throws IOException {
        if (!args.isObject()) {
            throw new IllegalArgumentException("Arguments must be an object");
        }
        if (KNOWLEDGE.equals(name)) {
            var query = args.path("query");
            if (args.size() != 1 || !query.isTextual() || query.asText().isBlank() || query.asText().length() > 500) {
                throw new IllegalArgumentException("Invalid query");
            }
            return json.valueToTree(knowledge.search(query.asText(), false));
        }
        String kind = OPERATIONS.get(name);
        if (kind == null || !args.isEmpty()) {
            throw new IllegalArgumentException("Invalid tool or arguments");
        }
        String correlationId = org.slf4j.MDC.get("traceId");
        var transport = HttpClientStreamableHttpTransport.builder(mcpUrl).endpoint("/mcp")
                .connectTimeout(Duration.ofSeconds(2))
                .customizeRequest(request -> {
                    request.header("Authorization", "Bearer " + token);
                    if (correlationId != null) {
                        request.header("X-Correlation-Id", correlationId);
                    }
                }).build();
        try (var client = McpClient.sync(transport).requestTimeout(Duration.ofSeconds(5)).build()) {
            client.initialize();
            boolean discovered = client.listTools().tools().stream().anyMatch(tool -> name.equals(tool.name()));
            if (!discovered) {
                throw new IllegalStateException("Required MCP tool is unavailable");
            }
            var result = client.callTool(new CallToolRequest(name, Map.of("service", "payment-service",
                    "environment", "local", "from", from.toString(), "to", to.toString(), "limit", 12)));
            if (Boolean.TRUE.equals(result.isError()) || result.content().size() != 1
                    || !(result.content().getFirst() instanceof TextContent text)) {
                throw new IllegalStateException("MCP source unavailable");
            }
            return json.readTree(text.text());
        }
    }
}
