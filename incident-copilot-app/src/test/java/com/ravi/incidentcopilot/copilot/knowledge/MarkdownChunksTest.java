package com.ravi.incidentcopilot.copilot.knowledge;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MarkdownChunksTest {
    @Test
    void preservesOriginalOffsetsWithUnicodeAndOverlap() {
        String content = "# Measurements\n" + "📈".repeat(900) + "\n## Timing\nThe index was busy.";
        var chunks = MarkdownChunks.split(content, "Runbook");
        assertThat(chunks).hasSize(3);
        assertThat(chunks.get(1).start()).isLessThan(chunks.getFirst().end());
        assertThat(chunks.getLast().heading()).isEqualTo("Timing");
        assertThat(chunks).allSatisfy(chunk -> {
            assertThat(chunk.text()).isEqualTo(content.substring(chunk.start(), chunk.end()));
            assertThat(Character.isLowSurrogate(chunk.text().charAt(0))).isFalse();
            assertThat(Character.isHighSurrogate(chunk.text().charAt(chunk.text().length() - 1))).isFalse();
        });
    }

    @Test
    void demoEmbeddingsAreRepeatableAndLiveCannotUseThem() {
        var demo = new KnowledgeEmbedding("demo", "demo", "demo-test-embedding-v1", 768, "", "", "");
        assertThat(demo.vector("lookup timeout", true).split(",")).hasSize(768);
        assertThat(demo.vector("lookup timeout", true)).isEqualTo(demo.vector("lookup timeout", false));
        assertThatThrownBy(() -> new KnowledgeEmbedding("live", "demo", "demo-test-embedding-v1",
                768, "", "", "")).isInstanceOf(IllegalArgumentException.class);
    }
}
