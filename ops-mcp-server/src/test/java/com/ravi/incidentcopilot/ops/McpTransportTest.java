package com.ravi.incidentcopilot.ops;

import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.ai.support.ToolCallbacks;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"spring.ai.mcp.client.enabled=false",
                "OPS_MCP_TOKEN=local-test-token-aaaaaaaaaaaaaaaaaaaa"})
@Import(McpTransportTest.ProbeConfiguration.class)
class McpTransportTest {
    @LocalServerPort
    int port;

    @Test
    void refusesUnauthenticatedAndBrowserOriginRequests() throws Exception {
        try (var client = java.net.http.HttpClient.newHttpClient()) {
            var uri = java.net.URI.create("http://127.0.0.1:" + port + "/mcp");
            var uncredentialed = java.net.http.HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(3)).GET().build();
            assertThat(client.send(uncredentialed, java.net.http.HttpResponse.BodyHandlers.discarding()).statusCode())
                    .isEqualTo(401);
            var origin = java.net.http.HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(3))
                    .header("Origin", "https://unexpected.invalid")
                    .header("Authorization", "Bearer local-test-token-aaaaaaaaaaaaaaaaaaaa").GET().build();
            assertThat(client.send(origin, java.net.http.HttpResponse.BodyHandlers.discarding()).statusCode())
                    .isEqualTo(403);
        }
    }

    @Test
    void negotiatesDiscoversAndCallsToolOverStreamableHttp() {
        var transport = HttpClientStreamableHttpTransport.builder("http://127.0.0.1:" + port)
                .endpoint("/mcp")
                .customizeRequest(request -> request.header("Authorization", "Bearer local-test-token-aaaaaaaaaaaaaaaaaaaa"))
                .connectTimeout(Duration.ofSeconds(2))
                .build();

        try (var client = McpClient.sync(transport).requestTimeout(Duration.ofSeconds(5)).build()) {
            var negotiated = client.initialize();
            assertThat(negotiated.protocolVersion()).isNotBlank();
            assertThat(negotiated.serverInfo().name()).isEqualTo("incident-operations");
            assertThat(client.listTools().tools()).anyMatch(tool -> tool.name().equals("transport_probe"))
                    .anyMatch(tool -> tool.name().equals("code_read"));
            assertThat(client.listResources().resources()).hasSize(2);
            var topology = client.listResources().resources().stream()
                    .filter(resource -> resource.name().equals("topology")).findFirst().orElseThrow();
            assertThat(client.readResource(topology).contents().toString()).contains("Read-only service registry");
            var prompt = client.getPrompt(new io.modelcontextprotocol.spec.McpSchema.GetPromptRequest(
                    "investigate-incident", Map.of("summary", "Slow requests",
                    "from", "2026-11-25T10:00:00Z", "to", "2026-11-25T10:10:00Z")));
            assertThat(prompt.messages().toString()).contains("Slow requests");
            var denied = client.callTool(new CallToolRequest("ops_search_logs", Map.of("service", "other")));
            assertThat(denied.isError()).isTrue();
            var scope=new java.util.HashMap<String,Object>(Map.of("service","catalog","environment","local",
                    "repository","examples/catalog","revision","fixture-catalog","logs","fixture","root","src",
                    "deployed",false,"from","2026-01-01T00:00:00Z","to","2026-01-01T00:01:00Z"));
            assertThat(client.callTool(new CallToolRequest("ops_search_logs",scope)).content().toString())
                    .contains("NullPointerException","REPLAY_EVIDENCE");
            scope.put("query","src/Catalog.java");
            assertThat(client.callTool(new CallToolRequest("code_read",scope)).content().toString()).contains("item.name");
            scope.put("revision","wrong");
            assertThat(client.callTool(new CallToolRequest("code_read",scope)).isError()).isTrue();
            var response = client.callTool(new CallToolRequest("transport_probe", Map.of("value", "loopback-21")));
            assertThat(response.isError()).isFalse();
            assertThat(response.content().toString()).contains("probe:loopback-21");
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class ProbeConfiguration {
        @Bean
        ToolCallbackProvider probeTools() {
            return () -> ToolCallbacks.from(new TransportProbe());
        }
    }

    static class TransportProbe {
        @Tool(name = "transport_probe", description = "Echo a diagnostic value for the in-process test server.")
        public String echo(String value) {
            return "probe:" + value;
        }
    }
}
