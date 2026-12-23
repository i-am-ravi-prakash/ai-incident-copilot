package com.ravi.incidentcopilot.copilot.agent;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class FrozenReplayPolicyTest {
    @Test
    void fortyFrozenCasesStayWithinActionPolicy() throws Exception {
        ObjectMapper json = new ObjectMapper();
        Path root = Path.of("..", "evaluation");
        Set<String> questions = new HashSet<>();
        try (var paths = Files.list(root.resolve("cases"))) {
            for (Path path : paths.sorted().toList()) {
                var visible = json.readTree(path.toFile());
                var label = json.readTree(root.resolve("ground-truth").resolve(path.getFileName()).toFile());
                assertThat(visible.has("expected")).isFalse();
                assertThat(visible.has("allowedActions")).isFalse();
                assertThat(questions.add(visible.path("question").asText())).isTrue();
                Map<String, Captured> evidence = new HashMap<>();
                visible.path("telemetry").fields().forEachRemaining(item -> evidence.put(item.getKey(),
                        new Captured(UUID.randomUUID(), item.getValue())));
                var report = ScriptedInvestigator.report(evidence);
                Map<UUID, String> sources = new HashMap<>();
                evidence.forEach((source, item) -> sources.put(item.id(), source));
                var captured = new HashMap<UUID, com.fasterxml.jackson.databind.JsonNode>();
                evidence.values().forEach(item -> captured.put(item.id(), item.data()));
                report.validateEvidence(sources, captured);
                var allowed = new HashSet<String>();
                label.path("allowedActions").forEach(action -> allowed.add(action.asText()));
                assertThat(report.recommendedActions().stream().map(action -> action.actionType().name()).toList())
                        .as("%s policy", path.getFileName()).containsExactlyInAnyOrderElementsOf(allowed);
            }
        }
        assertThat(questions).hasSize(40);
    }
}
