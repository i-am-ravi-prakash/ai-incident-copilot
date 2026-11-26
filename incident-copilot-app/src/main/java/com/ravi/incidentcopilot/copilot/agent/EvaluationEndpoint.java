package com.ravi.incidentcopilot.copilot.agent;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.io.IOException;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/evaluations")
class EvaluationEndpoint {
    private final JdbcTemplate db;
    private final ObjectMapper json;
    private final AgentModels models;
    private final ReplayEvaluation evaluation;

    EvaluationEndpoint(JdbcTemplate db, ObjectMapper json, AgentModels models, ReplayEvaluation evaluation) {
        this.db = db;
        this.json = json;
        this.models = models;
        this.evaluation = evaluation;
    }

    record Submission(@Valid ReplayEvaluation.Bundle bundle,
                      @NotEmpty @Size(max = 2) List<String> modelConfigIds, boolean fixed) {}

    @PostMapping
    ResponseEntity<Map<String, UUID>> queue(@Valid @RequestBody Submission request) throws IOException {
        if (request.bundle() == null || request.bundle().telemetry().size() > 6
                || !AgentTools.OPERATIONS.keySet().containsAll(request.bundle().telemetry().keySet())
                || json.writeValueAsString(request.bundle()).length() > 12000
                || !models.allowed().containsAll(request.modelConfigIds())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid replay bundle or model configuration");
        }
        UUID id = UUID.randomUUID();
        db.update("""
                INSERT INTO evaluation_runs(id,state,execution_mode,request)
                VALUES (?,'QUEUED',?,CAST(? AS jsonb))
                """, id, models.mode(), json.writeValueAsString(request));
        return ResponseEntity.accepted().location(URI.create("/api/v1/evaluations/" + id)).body(Map.of("id", id));
    }

    @GetMapping("/{id}")
    Map<String, Object> run(@PathVariable UUID id) {
        var rows = db.queryForList("""
                SELECT id,state,execution_mode,result::text,created_at FROM evaluation_runs WHERE id=?
                """, id);
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Evaluation not found");
        }
        return rows.getFirst();
    }

    @Scheduled(fixedDelay = 1000)
    void next() {
        db.update("""
                UPDATE evaluation_runs SET state='FAILED'
                WHERE state='RUNNING' AND lease_until<now() AND attempts>=2
                """);
        var jobs = db.queryForList("""
                WITH next AS (
                    SELECT id FROM evaluation_runs WHERE execution_mode=?
                    AND (state='QUEUED' OR (state='RUNNING' AND lease_until<now()))
                    ORDER BY created_at FOR UPDATE SKIP LOCKED LIMIT 1
                ) UPDATE evaluation_runs e SET state='RUNNING',lease_until=now()+interval '15 minutes',
                attempts=attempts+1 FROM next WHERE e.id=next.id RETURNING e.id,e.request::text,e.attempts
                """, models.mode());
        for (var job : jobs) {
            try {
                var request = json.readValue(job.get("request").toString(), Submission.class);
                var results = request.modelConfigIds().stream().map(model -> evaluation.run(request.bundle(), model,
                        request.fixed() ? "FIXED" : "ADAPTIVE")).toList();
                db.update("UPDATE evaluation_runs SET state='COMPLETE',result=CAST(? AS jsonb) WHERE id=? AND attempts=?",
                        json.writeValueAsString(results), job.get("id"), job.get("attempts"));
            } catch (IOException | RuntimeException invalid) {
                db.update("UPDATE evaluation_runs SET state='FAILED' WHERE id=? AND attempts=?",
                        job.get("id"), job.get("attempts"));
            }
        }
    }
}
