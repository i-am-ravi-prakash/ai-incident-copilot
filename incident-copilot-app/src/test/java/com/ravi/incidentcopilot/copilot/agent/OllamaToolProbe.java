package com.ravi.incidentcopilot.copilot.agent;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.UserMessage;
import static org.assertj.core.api.Assertions.assertThat;

/** Run explicitly with -Dtest=OllamaToolProbe. No hosted provider or real operation is invoked. */
class OllamaToolProbe {
    @Test
    void providerReturnsANativeReadOnlyToolRequest() throws Exception {
        String model = System.getenv().getOrDefault("OLLAMA_CHAT_MODEL", "qwen2.5:7b");
        int port = Integer.parseInt(System.getenv().getOrDefault("OLLAMA_PORT", "11434"));
        var models = new AgentModels("live", AgentModels.OLLAMA, "http://127.0.0.1:" + port,
                4096, model, "", "");
        var result = AgentModels.call(models.connect(AgentModels.OLLAMA), List.of(new UserMessage(
                "Call ops_search_logs once with no arguments to inspect the incident logs.")));
        var calls = result.getResult().getOutput().getToolCalls();
        assertThat(calls).hasSize(1);
        var call = calls.getFirst();
        assertThat(call.name()).isEqualTo("ops_search_logs");
        var arguments = new ObjectMapper().readTree(call.arguments());
        assertThat(arguments.isObject() && arguments.isEmpty()).isTrue();
    }
}
