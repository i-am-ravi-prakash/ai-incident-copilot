package com.ravi.incidentcopilot.copilot.agent;

import java.time.Duration;
import java.util.List;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.ollama.OllamaChatModel;
import org.springframework.ai.ollama.api.OllamaApi;
import org.springframework.ai.ollama.api.OllamaChatOptions;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.retry.support.RetryTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class AgentModels {
    public static final String DEMO = "demo-investigator";
    public static final String OLLAMA = "local-investigator";
    public static final String OPENAI = "hosted-investigator";
    private final String mode;
    private final String defaultConfig;
    private final String ollamaUrl;
    private final String ollamaModel;
    private final int contextSize;
    private final String openaiModel;
    private final String openaiKey;

    AgentModels(@Value("${APP_MODE:demo}") String mode,
                @Value("${CHAT_MODEL_CONFIG_ID:demo-investigator}") String defaultConfig,
                @Value("${OLLAMA_BASE_URL:http://127.0.0.1:11434}") String ollamaUrl,
                @Value("${OLLAMA_CONTEXT_SIZE:16384}") int contextSize,
                @Value("${OLLAMA_CHAT_MODEL:qwen2.5:7b}") String ollamaModel,
                @Value("${OPENAI_CHAT_MODEL:gpt-4.1-mini}") String openaiModel,
                @Value("${OPENAI_API_KEY:}") String openaiKey) {
        this.contextSize = Math.clamp(contextSize, 4096, 16384);
        this.mode = mode;
        this.defaultConfig = defaultConfig;
        this.ollamaUrl = ollamaUrl;
        this.ollamaModel = ollamaModel;
        this.openaiModel = openaiModel;
        this.openaiKey = openaiKey;
        requireAllowed(defaultConfig);
    }

    public String mode() { return mode; }
    public String defaultConfig() { return defaultConfig; }

    public List<String> allowed() {
        return switch (mode) {
            case "demo" -> List.of(DEMO);
            case "live" -> List.of(OLLAMA, OPENAI);
            default -> List.of();
        };
    }

    public String requireAllowed(String requested) {
        String selected = requested == null || requested.isBlank() ? defaultConfig : requested;
        if (!allowed().contains(selected)) {
            throw new IllegalArgumentException("Model configuration is unavailable in this execution mode");
        }
        return selected;
    }

    public String provider(String id) {
        return switch (id) {
            case DEMO -> "scripted";
            case OLLAMA -> "ollama";
            case OPENAI -> "openai";
            default -> throw new IllegalArgumentException("Unknown provider");
        };
    }

    public String model(String id) {
        return switch (id) {
            case DEMO -> "incident-rules-v1";
            case OLLAMA -> ollamaModel;
            case OPENAI -> openaiModel;
            default -> throw new IllegalArgumentException("Unknown model");
        };
    }

    boolean compact(String id) {
        return OLLAMA.equals(id) && contextSize==4096;
    }

    ChatModel localReport(Object schema) {
        requireAllowed(OLLAMA);
        var api=OllamaApi.builder().baseUrl(ollamaUrl).restClientBuilder(http(120)).build();
        return OllamaChatModel.builder().ollamaApi(api).retryTemplate(RetryTemplate.builder().maxAttempts(1).build())
                .defaultOptions(OllamaChatOptions.builder().model(ollamaModel).temperature(0.0)
                        .numPredict(1200).numCtx(contextSize).format(schema).build()).build();
    }

    ChatModel connect(String id) {
        requireAllowed(id);
        if (OLLAMA.equals(id)) {
            var api = OllamaApi.builder().baseUrl(ollamaUrl).restClientBuilder(http(120)).build();
            return OllamaChatModel.builder().ollamaApi(api).retryTemplate(RetryTemplate.builder().maxAttempts(1).build())
                    .defaultOptions(OllamaChatOptions.builder().model(ollamaModel).temperature(0.0)
                            .numPredict(1600).numCtx(contextSize).toolCallbacks(AgentTools.definitions())
                            .internalToolExecutionEnabled(false).build()).build();
        }
        if (OPENAI.equals(id) && !openaiKey.isBlank()) {
            return OpenAiChatModel.builder().openAiApi(OpenAiApi.builder().apiKey(openaiKey)
                            .restClientBuilder(http(45)).build())
                    .retryTemplate(RetryTemplate.builder().maxAttempts(1).build())
                    .defaultOptions(OpenAiChatOptions.builder().model(openaiModel).temperature(0.0)
                            .maxCompletionTokens(1600).parallelToolCalls(false).store(false)
                            .toolCallbacks(AgentTools.definitions()).internalToolExecutionEnabled(false).build()).build();
        }
        throw new IllegalStateException("Chat model unavailable or application credentials missing");
    }

    static ChatResponse call(ChatModel model, List<Message> messages) {
        return model.call(new Prompt(messages));
    }

    static RestClient.Builder http(int seconds) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(seconds));
        return RestClient.builder().requestFactory(factory);
    }
}
