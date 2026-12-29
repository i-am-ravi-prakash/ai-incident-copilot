package com.ravi.incidentcopilot.copilot.agent;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ravi.incidentcopilot.copilot.knowledge.KnowledgeStore;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

@Component
class ReplayEvaluation {
    private final AgentModels models;
    private final KnowledgeStore knowledge;
    private final ObjectMapper json;
    private final String prompt;

    ReplayEvaluation(AgentModels models, KnowledgeStore knowledge, ObjectMapper json) throws IOException {
        this.models = models;
        this.knowledge = knowledge;
        this.json = json;
        prompt = new ClassPathResource("prompts/investigator-system-v2.md").getContentAsString(StandardCharsets.UTF_8);
    }

    record Bundle(@NotBlank @Pattern(regexp = "[a-z0-9-]{1,80}") String id,
                  @NotBlank @Pattern(regexp = "[a-z0-9-]{1,80}") String version,
                  @NotBlank @Size(max = 500) String question,
                  @NotBlank @Pattern(regexp = "[A-Za-z0-9._-]{1,80}") String service,
                  @NotBlank @Pattern(regexp = "[A-Za-z0-9._-]{1,80}") String environment,
                  @NotBlank @Pattern(regexp = "REPLAY_EVIDENCE") String evidenceOrigin,
                  @NotNull Map<String, JsonNode> telemetry) {}

    record Result(String mode, String model, String strategy, String evidenceOrigin, String datasetVersion,
                  Report report, Map<UUID, JsonNode> evidence, List<String> calls, List<String> semantic,
                  List<String> hybrid, long durationMs, Integer tokens, Double cost, String failure) {}

    Result run(Bundle bundle, String model, String strategy) {
        long start = System.nanoTime();
        var replay = new Context(bundle);
        Report report = null;
        Integer tokens = null;
        String failure = null;
        List<String> semantic = List.of();
        List<String> hybrid = List.of();
        try {
            semantic = keys(knowledge.search(bundle.question(), true,bundle.service(),bundle.environment()));
            hybrid = keys(knowledge.search(bundle.question(), false,bundle.service(),bundle.environment()));
            if (AgentModels.DEMO.equals(model)) {
                var checks = new LinkedHashMap<String, Captured>();
                for (String name : ScriptedInvestigator.CHECKS) {
                    var item = replay.get(name, json.createObjectNode());
                    if (item != null) {
                        checks.put(name, item);
                    }
                }
                var item = replay.get(AgentTools.KNOWLEDGE, json.valueToTree(Map.of("query", ScriptedInvestigator.query(checks))));
                if (item != null) {
                    checks.put(AgentTools.KNOWLEDGE, item);
                }
                report = ScriptedInvestigator.report(checks);
            } else {
                var output = nativeReplay(model, strategy, replay);
                report = output.report();
                tokens = output.tokens();
            }
            report.validateEvidence(replay.sources, replay.evidence);
            report = report.requireCitedHypothesis();
        } catch (RuntimeException | IOException error) {
            report = null;
            failure = "EVALUATION_DEPENDENCY_OR_OUTPUT_FAILED";
        }
        return new Result(models.mode(), model, strategy, "REPLAY_EVIDENCE", bundle.version(), report,
                replay.evidence, replay.calls, semantic, hybrid, Duration.ofNanos(System.nanoTime() - start).toMillis(),
                tokens, null, failure);
    }

    private static List<String> keys(List<KnowledgeStore.SearchHit> hits) {
        return hits.stream().map(KnowledgeStore.SearchHit::sourceKey).distinct().toList();
    }

    private NativeResult nativeReplay(String modelId, String strategy, Context replay) throws IOException {
        var model = models.connect(modelId);
        List<Message> context = new ArrayList<>();
        context.add(new SystemMessage(prompt));
        context.add(new UserMessage(replay.bundle.question()));
        boolean fixed = "FIXED".equals(strategy);
        if (fixed) {
            for (String name : ScriptedInvestigator.CHECKS) {
                replay.get(name, json.createObjectNode());
            }
            replay.get(AgentTools.KNOWLEDGE, json.valueToTree(Map.of("query", replay.bundle.question())));
            context.add(new UserMessage("Read-only frozen evidence: " + json.writeValueAsString(replay.evidence)
                    + "\nReturn the final report using this evidence without requesting additional tools."));
        }
        int tokens = 0;
        boolean knownUsage = true;
        Instant deadline = Instant.now().plusSeconds(150);
        for (int turn = 0; turn < 4 && Instant.now().isBefore(deadline) && tokens < 16000; turn++) {
            if (context.stream().mapToInt(message -> message.getText() == null ? 0 : message.getText().length()).sum() > 30000) {
                throw new IllegalStateException("Replay context budget exhausted");
            }
            var result = AgentModels.call(model, context);
            var usage = result.getMetadata().getUsage();
            if (usage == null || usage.getTotalTokens() == null) {
                knownUsage = false;
            } else {
                tokens += usage.getTotalTokens();
            }
            var output = result.getResult().getOutput();
            if (!output.hasToolCalls()) {
                if ((!fixed && replay.calls.isEmpty()) || output.getText().length() > 16000) {
                    throw new IllegalArgumentException("Replay tool capability or output invalid");
                }
                return new NativeResult(json.readValue(output.getText(), Report.class), knownUsage ? tokens : null);
            }
            if (fixed || output.getToolCalls().size() > 3) {
                throw new IllegalArgumentException("Unexpected replay tool calls");
            }
            var responses = new ArrayList<ToolResponseMessage.ToolResponse>();
            for (var call : output.getToolCalls()) {
                var data = replay.get(call.name(), json.readTree(call.arguments()));
                var body = data == null ? Map.of("error", "REPLAY_SOURCE_UNAVAILABLE")
                        : Map.of("evidenceId", data.id(), "data", data.data());
                responses.add(new ToolResponseMessage.ToolResponse(call.id(), call.name(), json.writeValueAsString(body)));
            }
            context.add(output);
            context.add(ToolResponseMessage.builder().responses(responses).build());
        }
        throw new IllegalStateException("Replay model budget exhausted");
    }

    private record NativeResult(Report report, Integer tokens) {}

    private final class Context {
        final Bundle bundle;
        final List<String> calls = new ArrayList<>();
        final Map<UUID, String> sources = new HashMap<>();
        final Map<UUID, JsonNode> evidence = new LinkedHashMap<>();

        Context(Bundle bundle) {
            this.bundle = bundle;
        }

        Captured get(String name, JsonNode input) {
            if (input == null || !input.isObject() || calls.size() >= 12) {
                throw new IllegalArgumentException("Replay tool arguments or budget invalid");
            }
            JsonNode value;
            if (AgentTools.KNOWLEDGE.equals(name)) {
                var query = input.path("query");
                if (input.size() != 1 || !query.isTextual() || query.asText().isBlank() || query.asText().length() > 500) {
                    throw new IllegalArgumentException("Invalid replay query");
                }
                value = json.valueToTree(knowledge.search(query.asText(), false,bundle.service(),bundle.environment()));
            } else if (AgentTools.OPERATIONS.containsKey(name) && (input.isEmpty() || !name.equals("ops_search_logs"))) {
                value = bundle.telemetry().get(name);
            } else {
                throw new IllegalArgumentException("Forbidden replay tool or arguments");
            }
            calls.add(name);
            if (value == null) {
                return null;
            }
            var id = UUID.nameUUIDFromBytes((bundle.id() + ":" + name + ":" + input).getBytes(StandardCharsets.UTF_8));
            sources.put(id, name);
            evidence.put(id, value);
            return new Captured(id, value);
        }
    }
}
