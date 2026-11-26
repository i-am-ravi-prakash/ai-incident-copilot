package com.ravi.incidentcopilot.copilot.knowledge;

import java.time.Duration;
import java.util.Arrays;
import java.util.Locale;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.ollama.OllamaEmbeddingModel;
import org.springframework.ai.ollama.api.OllamaApi;
import org.springframework.ai.ollama.api.OllamaEmbeddingOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
class KnowledgeEmbedding {
    static final int DIMENSIONS = 768;
    final String mode;
    final String model;
    final String provider;
    final String digest;
    final String preprocessing;
    private final EmbeddingModel live;

    KnowledgeEmbedding(@Value("${APP_MODE:demo}") String mode,
            @Value("${EMBEDDING_PROVIDER:demo}") String provider,
            @Value("${EMBEDDING_MODEL:demo-test-embedding-v1}") String model,
            @Value("${EMBEDDING_DIMENSIONS:768}") int dimension,
            @Value("${OLLAMA_BASE_URL:http://127.0.0.1:11434}") String baseUrl,
            @Value("${OLLAMA_EMBEDDING_MODEL:}") String liveModel,
            @Value("${EMBEDDING_MODEL_DIGEST:}") String digest) {
        if (dimension != DIMENSIONS) {
            throw new IllegalArgumentException("This schema requires an embedding dimension of 768");
        }
        this.mode = mode;
        this.provider = provider;
        if ("demo".equals(mode) && "demo".equals(provider) && "demo-test-embedding-v1".equals(model)) {
            this.model = model;
            this.digest = "builtin-v1";
            this.preprocessing = "signed-token-hash";
            this.live = null;
        } else if ("live".equals(mode) && "ollama".equals(provider)
                && "nomic-embed-text:v1.5".equals(liveModel) && digest.matches("[a-f0-9]{12,64}")) {
            this.model = liveModel;
            this.digest = digest;
            this.preprocessing = "nomic-search-prefix-v1";
            var factory = new SimpleClientHttpRequestFactory();
            factory.setConnectTimeout(Duration.ofSeconds(3));
            factory.setReadTimeout(Duration.ofSeconds(40));
            this.live = OllamaEmbeddingModel.builder().ollamaApi(OllamaApi.builder().baseUrl(baseUrl)
                            .restClientBuilder(RestClient.builder().requestFactory(factory)).build())
                    .defaultOptions(OllamaEmbeddingOptions.builder().model(liveModel).truncate(false).build())
                    .build();
        } else {
            throw new IllegalArgumentException("Embedding configuration does not match execution mode");
        }
    }

    String vector(String text, boolean query) {
        float[] values = live == null ? demo(text)
                : live.embed((query ? "search_query: " : "search_document: ") + text);
        if (values.length != DIMENSIONS) {
            throw new IllegalStateException("Unexpected embedding dimension");
        }
        double squared = 0;
        for (float value : values) {
            if (!Float.isFinite(value)) {
                throw new IllegalStateException("Embedding contains a non-finite value");
            }
            squared += (double) value * value;
        }
        if (squared == 0) {
            throw new IllegalStateException("Embedding is zero");
        }
        return Arrays.toString(values);
    }

    private static float[] demo(String text) {
        float[] values = new float[DIMENSIONS];
        values[0] = 1;
        for (String token : text.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}_]+")) {
            if (!token.isBlank()) {
                int hash = token.hashCode();
                values[1 + Math.floorMod(hash, DIMENSIONS - 1)] += (hash & 1) == 0 ? 1 : -1;
            }
        }
        return values;
    }
}
