package com.ravi.incidentcopilot.copilot.agent;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ravi.incidentcopilot.contracts.ServiceRegistry;
import com.ravi.incidentcopilot.contracts.Redact;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Semaphore;
import jakarta.annotation.PreDestroy;
import org.slf4j.MDC;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Component
class AgentWorker {
    private final JdbcTemplate db;
    private final ObjectMapper json;
    private final AgentTools tools;
    private final AgentModels models;
    private final ServiceRegistry registry;
    private final TransactionTemplate transaction;
    private final UUID owner = UUID.randomUUID();
    private final String prompt;
    private final String promptHash;
    private final String localPrompt;
    private final com.fasterxml.jackson.databind.node.ObjectNode reportSchema;
    private final String repairPrompt;
    private final int maxTurns;
    private final int maxTools;
    private final Semaphore admission;
    private final ExecutorService workers = Executors.newVirtualThreadPerTaskExecutor();
    private final Map<UUID, Run> active = new ConcurrentHashMap<>();

    AgentWorker(JdbcTemplate db, ObjectMapper json, AgentTools tools, AgentModels models, ServiceRegistry registry,
                PlatformTransactionManager tx, @Value("${MAX_MODEL_TURNS:8}") int maxTurns,
                @Value("${MAX_TOOL_CALLS:12}") int maxTools,
                @Value("${MAX_CONCURRENT_INVESTIGATIONS:2}") int concurrency) throws IOException {
        this.db = db;
        this.json = json;
        this.tools = tools;
        this.models = models;
        this.registry = registry;
        transaction = new TransactionTemplate(tx);
        this.maxTurns = Math.clamp(maxTurns, 1, 8);
        this.maxTools = Math.clamp(maxTools, 1, 12);
        admission = new Semaphore(Math.clamp(concurrency, 1, 4));
        prompt = new ClassPathResource("prompts/investigator-system-v2.md").getContentAsString(StandardCharsets.UTF_8);
        repairPrompt = new ClassPathResource("prompts/report-repair-v1.md").getContentAsString(StandardCharsets.UTF_8);
        String schema = new ClassPathResource("prompts/report-schema-v1.json").getContentAsString(StandardCharsets.UTF_8);
        localPrompt = new ClassPathResource("prompts/local-report.md").getContentAsString(StandardCharsets.UTF_8);
        reportSchema = (com.fasterxml.jackson.databind.node.ObjectNode)json.readTree(schema);
        promptHash = digest(prompt + repairPrompt + schema + localPrompt);
    }

    record Run(UUID id, long fence, String config, String question, Instant start, Instant end, Instant deadline, String mapping) {}
    record ToolResult(JsonNode response, Captured captured) {}

    @Scheduled(fixedDelay = 750)
    void dispatch() {
        int capacity = admission.availablePermits();
        for (int slot = 0; slot < capacity && admission.tryAcquire(); slot++) {
            workers.submit(() -> {
                try {
                    investigate();
                } finally {
                    admission.release();
                }
            });
        }
    }

    @Scheduled(fixedDelay = 20000)
    void heartbeat() {
        active.values().forEach(this::refresh);
    }

    @PreDestroy
    void stop() {
        workers.shutdownNow();
    }

    private void investigate() {
        var runs = db.query("""
                WITH candidate AS (
                    SELECT id FROM investigations WHERE execution_mode=? AND
                    (state='QUEUED' OR (state='RUNNING' AND lease_expires_at<now()))
                    ORDER BY created_at FOR UPDATE SKIP LOCKED LIMIT 1
                ), claimed AS (
                    UPDATE investigations i SET state='RUNNING',fence=i.fence+1,lease_owner=?,
                    lease_expires_at=now()+interval '150 seconds', started_at=COALESCE(started_at,now()),
                    prompt_version='investigator-v2',prompt_hash=?,updated_at=now()
                    FROM candidate WHERE i.id=candidate.id RETURNING i.*
                )
                SELECT c.id,c.fence,c.model_config_id,concat(i.summary,' ',COALESCE(c.followup_question,i.question)),i.window_start,i.window_end,c.started_at,i.mapping::text
                FROM claimed c JOIN incidents i ON i.id=c.incident_id
                """, (row, index) -> new Run(row.getObject(1, UUID.class), row.getLong(2), row.getString(3),
                row.getString(4), row.getTimestamp(5).toInstant(), row.getTimestamp(6).toInstant(),
                row.getTimestamp(7).toInstant().plusSeconds(AgentModels.OLLAMA.equals(row.getString(3)) ? 600 : 180),row.getString(8)),
                models.mode(), owner, promptHash);
        for (Run run : runs) {
            active.put(run.id(), run);
            try (var trace = MDC.putCloseable("traceId", run.id().toString())) {
                var target = scope(run);
                if (!target.equals(registry.require(target.service(),target.environment()))) {
                    finish(run,Report.insufficient("Registered revision or scope changed. Submit a new incident."),"SCOPE_CHANGED");
                    continue;
                }
                Report report = AgentModels.DEMO.equals(run.config()) ? scripted(run) : nativeChat(run);
                validateEvidence(run, report);
                finish(run, report.requireCitedHypothesis(), null);
            } catch (ModelFailure failure) {
                finish(run, Report.insufficient("The chat provider failed. Inspect the model step."), failure.getMessage());
            } catch (BudgetExceeded budget) {
                finish(run, Report.insufficient("The persisted investigation budget was exhausted."), "BUDGET_EXHAUSTED");
            } catch (RuntimeException | IOException failure) {
                finish(run, Report.insufficient("An investigation dependency or model response failed."),
                        "INVESTIGATION_FAILED");
            } finally {
                active.remove(run.id(), run);
            }
        }
    }

    private ServiceRegistry.Target scope(Run run) {
        try {
            return json.readValue(run.mapping(),ServiceRegistry.Target.class);
        } catch (IOException failure) {
            throw new IllegalStateException("Invalid scope",failure);
        }
    }

    private Report scripted(Run run) {
        var checks = new LinkedHashMap<String, Captured>();
        java.util.function.BiFunction<String,Map<String,Object>,Captured> call = (name,args) -> {
            var result = invoke(run,name,encode(args)).captured();
            if (result != null) checks.put(name,result);
            return result;
        };
        var logs = call.apply("ops_search_logs",Map.of());
        StackFrame.capture(logs,call);
        if (scope(run).metrics()) call.apply("ops_service_metrics",Map.of());
        if (scope(run).diagnostics()) call.apply("ops_database_diagnostics",Map.of());
        call.apply("code_changes",Map.of());
        call.apply(AgentTools.KNOWLEDGE, Map.of("query",ScriptedInvestigator.query(checks)));
        return ScriptedInvestigator.report(checks);
    }

    private Report nativeChat(Run run) throws IOException {
        var model = models.connect(run.config());
        List<Message> messages = new ArrayList<>();
        messages.add(new SystemMessage(prompt));
        messages.add(new UserMessage(encode(Map.of("question", Redact.text(run.question()), "service", scope(run).service(),
                "environment", scope(run).environment(), "revision", scope(run).revision(), "deploymentConfirmed",scope(run).deployed(), "metricsAvailable",scope(run).metrics(), "diagnosticsAvailable",scope(run).diagnostics(), "windowStart", run.start(), "windowEnd", run.end()))));
        var earlier = db.queryForList("""
                SELECT id,source,excerpt::text FROM evidence_items
                WHERE investigation_id=? ORDER BY captured_at LIMIT 12
                """, run.id());
        boolean repaired = false;
        boolean requestedTools = !earlier.isEmpty();
        if (requestedTools) {
            String captured = encode(earlier);
            if (captured.length() <= 24000) {
                messages.add(new UserMessage("Earlier captured untrusted evidence for this run: " + captured));
            }
        }
        boolean enriched = false;
        while (true) {
            int number = reserve(run, true);
            if (messages.stream().mapToInt(message -> message.getText() == null ? 0 : message.getText().length()).sum() > 35000) {
                throw new BudgetExceeded();
            }
            long start = System.nanoTime();
            org.springframework.ai.chat.model.ChatResponse response;
            try {
                response = AgentModels.call(model, messages);
            } catch (RuntimeException failure) {
                String code = modelError(failure);
                step(run, number, "MODEL", "FAILED", models.provider(run.config()),
                        encode(Map.of("error", code)), start);
                throw new ModelFailure(code);
            }
            if (Instant.now().isAfter(run.deadline())) {
                throw new BudgetExceeded();
            }
            var output = response.getResult().getOutput();
            var usage = response.getMetadata().getUsage();
            var metadata = new LinkedHashMap<String, Object>();
            metadata.put("toolCount", output.getToolCalls().size());
            if (usage != null) {
                metadata.put("promptTokens", usage.getPromptTokens());
                metadata.put("completionTokens", usage.getCompletionTokens());
            }
            step(run, number, "MODEL", "COMPLETE", models.provider(run.config()), encode(metadata), start);
            if (output.hasToolCalls()) {
                if (output.getToolCalls().size() > 3) {
                    throw new BudgetExceeded();
                }
                requestedTools = true;
                var results = new ArrayList<ToolResponseMessage.ToolResponse>();
                for (var call : output.getToolCalls()) {
                    var result = invoke(run, call.name(), call.arguments());
                    var responseData = result.response();
                    // A small model may stop after logs. Attach one unambiguous frame under the same tool budget.
                    if (!enriched && "ops_search_logs".equals(call.name()) && (StackFrame.first(result.captured())!=null || scope(run).metrics())
                            && maxTools >= 6) {
                        enriched = true;
                        var additional = new LinkedHashMap<String, JsonNode>();
                        StackFrame.capture(result.captured(),(tool,input) -> {
                            var read = invoke(run,tool,encode(input));
                            additional.put(tool,read.response());
                            return read.captured();
                        });
                        if (scope(run).metrics()) {
                            var metrics=invoke(run,"ops_service_metrics","{}");
                            additional.put("ops_service_metrics",metrics.response());
                        }
                        responseData=json.valueToTree(Map.of("logs",responseData,"sourceContext",additional));
                    }
                    results.add(new ToolResponseMessage.ToolResponse(call.id(), call.name(), responseData.toString()));
                }
                if (enriched && models.compact(run.config()) && scope(run).metrics()) {
                    // Use a fresh context for reporting on memory-constrained machines.
                    // Keep the full evidence in PostgreSQL for validation and review.
                    var evidence=new ArrayList<Map<String,Object>>();
                    var ids=new ArrayList<String>();
                    for (var item:db.queryForList("""
                            SELECT id,source,excerpt::text FROM evidence_items WHERE investigation_id=?
                            ORDER BY captured_at LIMIT 12
                            """,run.id())) {
                        String source=item.get("source").toString();
                        if (!List.of("ops_search_logs","code_read","ops_service_metrics").contains(source)) continue;
                        JsonNode values=json.readTree(item.get("excerpt").toString()).path("values");
                        if (values.isEmpty()) continue;
                        String id=item.get("id").toString();
                        String text=values.toString();
                        evidence.add(Map.of("evidenceId",id,"source",source,"excerpt",text.substring(0,Math.min(text.length(),1500))));
                        ids.add(id);
                    }
                    if (ids.isEmpty()) return Report.insufficient("No operational evidence was available.");
                    model=models.localReport(LocalReport.schema(reportSchema,ids));
                    var question=messages.get(1);
                    messages.clear();
                    messages.add(new SystemMessage(localPrompt));
                    messages.add(question);
                    messages.add(new UserMessage(encode(evidence)));
                    continue;
                }
                messages.add(output);
                messages.add(ToolResponseMessage.builder().responses(results).build());
                continue;
            }
            try {
                if (!requestedTools || output.getText().length() > 16000) {
                    throw new IllegalArgumentException("Missing native tool use or excessive output");
                }
                var report = json.readerFor(Report.class).with(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                        .<Report>readValue(output.getText());
                validateEvidence(run, report);
                return report;
            } catch (RuntimeException | IOException invalid) {
                if (repaired) {
                    return Report.insufficient("The model output failed structured report or citation validation.");
                }
                repaired = true;
                messages.add(new UserMessage(repairPrompt));
            }
        }
    }

    private ToolResult invoke(Run run, String name, String raw) {
        long started = System.nanoTime();
        String key = digest(name + ":" + raw);
        var previous = db.query("""
                SELECT id,excerpt::text FROM evidence_items WHERE investigation_id=? AND source_key=?
                """, (row, index) -> captured(row.getObject(1, UUID.class), row.getString(2)), run.id(), key);
        int step = reserve(run, false);
        if (!previous.isEmpty()) {
            var cached = previous.getFirst();
            step(run, step, "TOOL", "REUSED", name, encode(Map.of("evidenceId", cached.id())), started);
            return response(cached);
        }
        try {
            if (raw == null || raw.length() > 2048) {
                throw new IllegalArgumentException("Tool input too long");
            }
            JsonNode data = tools.invoke(name, json.readTree(raw), run.start(), run.end(), scope(run));
            if (data == null || data.toString().length() > 11000) {
                throw new IllegalArgumentException("Tool result missing or beyond context limit");
            }
            UUID id = UUID.randomUUID();
            String serialized = data.toString();
            boolean stored = Boolean.TRUE.equals(transaction.execute(status -> {
                if (!refresh(run)) {
                    return false;
                }
                db.update("""
                        INSERT INTO evidence_items(id,investigation_id,source,source_key,excerpt,content_hash)
                        VALUES (?,?,?,?,CAST(? AS jsonb),?)
                        """, id, run.id(), name, key, serialized, digest(serialized));
                return true;
            }));
            if (!stored) {
                throw new BudgetExceeded();
            }
            step(run, step, "TOOL", "COMPLETE", name, encode(Map.of("evidenceId", id)), started);
            return response(new Captured(id, data));
        } catch (BudgetExceeded expired) {
            throw expired;
        } catch (RuntimeException | IOException unavailable) {
            var error = json.valueToTree(Map.of("error", unavailable instanceof IllegalArgumentException
                    ? "INVALID_ARGUMENT_OR_RESULT" : "SOURCE_UNAVAILABLE"));
            step(run, step, "TOOL", "FAILED", name, error.toString(), started);
            return new ToolResult(error, null);
        }
    }

    private boolean refresh(Run run) {
        return db.update("""
                UPDATE investigations SET lease_expires_at=now()+interval '150 seconds', updated_at=now()
                WHERE id=? AND state='RUNNING' AND lease_owner=? AND fence=? AND lease_expires_at>now()
                """, run.id(), owner, run.fence()) == 1;
    }

    private int reserve(Run run, boolean model) {
        if (Instant.now().isAfter(run.deadline())) {
            throw new BudgetExceeded();
        }
        String column = model ? "model_turns" : "tool_calls";
        var rows = db.query("""
                UPDATE investigations SET %1$s=%1$s+1,updated_at=now(),lease_expires_at=now()+interval '150 seconds'
                WHERE id=? AND state='RUNNING' AND lease_owner=? AND fence=? AND lease_expires_at>now() AND %1$s<?
                RETURNING model_turns+tool_calls
                """.formatted(column), (row, index) -> row.getInt(1),
                run.id(), owner, run.fence(), model ? maxTurns : maxTools);
        if (rows.isEmpty()) {
            throw new BudgetExceeded();
        }
        return rows.getFirst();
    }

    private void step(Run run, int sequence, String kind, String status, String name, String payload, long start) {
        transaction.executeWithoutResult(tx -> {
            if (refresh(run)) {
                String safeName = name != null && name.matches("[a-z_]{1,64}") ? name : "invalid_tool";
                db.update("""
                        INSERT INTO investigation_steps(investigation_id,sequence,kind,status,name,payload,duration_ms)
                        VALUES (?,?,?,?,?,CAST(? AS jsonb),?)
                        """, run.id(), sequence, kind, status, safeName, payload,
                        java.time.Duration.ofNanos(System.nanoTime() - start).toMillis());
            }
        });
    }

    private ToolResult response(Captured item) {
        return new ToolResult(json.valueToTree(Map.of("evidenceId", item.id(), "data", item.data())), item);
    }

    private Captured captured(UUID id, String data) {
        try {
            return new Captured(id, json.readTree(data));
        } catch (IOException error) {
            throw new IllegalStateException("Invalid stored evidence", error);
        }
    }

    private void validateEvidence(Run run, Report report) {
        var sources = new HashMap<UUID, String>();
        var data = new HashMap<UUID, JsonNode>();
        db.query("SELECT id,source,excerpt::text FROM evidence_items WHERE investigation_id=?", row -> {
            UUID id = row.getObject(1, UUID.class);
            sources.put(id, row.getString(2));
            data.put(id, captured(id, row.getString(3)).data());
        }, run.id());
        report.validateEvidence(sources, data);
    }

    private void finish(Run run, Report report, String error) {
        transaction.executeWithoutResult(tx -> {
            String state = report.disposition() == Report.Disposition.ANALYSIS_COMPLETE ? "ANALYSIS_COMPLETE" : "ESCALATED";
            int updated = db.update("""
                    UPDATE investigations SET state=?,error_code=?,lease_owner=NULL,lease_expires_at=NULL,updated_at=now(),
                    provider=?,chat_model=?
                    WHERE id=? AND state='RUNNING' AND lease_owner=? AND fence=? AND lease_expires_at>now()
                    """, state, error, models.provider(run.config()), models.model(run.config()), run.id(), owner, run.fence());
            if (updated == 1) {
                db.update("INSERT INTO reports(investigation_id,version,body) VALUES (?,1,CAST(? AS jsonb))",
                        run.id(), encode(report));
            }
        });
    }

    private String encode(Object value) {
        try {
            return json.writeValueAsString(value);
        } catch (IOException error) {
            throw new IllegalStateException("Could not encode investigation data");
        }
    }

    private static String digest(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException error) {
            throw new IllegalStateException("SHA-256 unavailable");
        }
    }

    static String modelError(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof java.net.SocketTimeoutException) return "MODEL_TIMEOUT";
            if (cause instanceof java.net.ConnectException || cause instanceof java.net.UnknownHostException)
                return "MODEL_UNREACHABLE";
            if (cause instanceof org.springframework.web.client.RestClientResponseException response)
                return "MODEL_HTTP_" + response.getStatusCode().value();
        }
        return "MODEL_REQUEST_FAILED";
    }

    private static final class ModelFailure extends RuntimeException {
        ModelFailure(String code) { super(code); }
    }

    private static class BudgetExceeded extends RuntimeException {}
}
