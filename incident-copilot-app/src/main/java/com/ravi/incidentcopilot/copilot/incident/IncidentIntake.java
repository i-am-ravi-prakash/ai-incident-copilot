package com.ravi.incidentcopilot.copilot.incident;

import com.ravi.incidentcopilot.contracts.Redact;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ravi.incidentcopilot.copilot.agent.AgentModels;
import com.ravi.incidentcopilot.contracts.ServiceRegistry;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class IncidentIntake {
    private final JdbcTemplate db;
    private final ObjectMapper json;

    private final AgentModels models;
    private final ServiceRegistry registry;

    IncidentIntake(JdbcTemplate db, ObjectMapper json, AgentModels models, ServiceRegistry registry) {
        this.registry = registry;
        this.db = db;
        this.json = json;
        this.models = models;
    }

    public record Request(
            @NotNull UUID sourceEventId,
            @NotNull @Pattern(regexp = ServiceRegistry.NAME) String service,
            @NotNull @Pattern(regexp = ServiceRegistry.NAME) String environment,
            @NotNull @Pattern(regexp = "LOW|MEDIUM|HIGH|CRITICAL") String severity,
            @NotBlank @Size(max = 500) String summary,
            @NotBlank @Size(max = 2000) String question,
            @NotNull Instant windowStart,
            @NotNull Instant windowEnd,
            @Size(max = 64) String modelConfigId,
            @Pattern(regexp = "manual") String source) {}

    public record Accepted(UUID incidentId, UUID investigationId) {}

    @Transactional
    public Accepted manual(Request request, String principal, String key) {
        validateWindow(request);
        try {
            models.requireAllowed(request.modelConfigId());
        } catch (IllegalArgumentException invalid) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid model configuration");
        }
        if (key == null || !key.matches("[A-Za-z0-9._:-]{1,128}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid idempotency key");
        }
        String hash = hash(request);
        UUID id = UUID.randomUUID();
        int added = db.update("""
                INSERT INTO idempotency_records (principal, endpoint, key, payload_hash, incident_id)
                VALUES (?, 'incident-create', ?, ?, ?) ON CONFLICT DO NOTHING
                """, principal, key, hash, id);
        if (added == 0) {
            var previous = db.queryForMap("""
                    SELECT payload_hash, incident_id FROM idempotency_records
                    WHERE principal = ? AND endpoint = 'incident-create' AND key = ?
                    """, principal, key);
            requireMatch(hash, previous.get("payload_hash"));
            return accepted((UUID) previous.get("incident_id"));
        }
        Accepted result = persist(request, "manual", request.windowEnd(), hash, id);
        if (!id.equals(result.incidentId())) {
            db.update("""
                    UPDATE idempotency_records SET incident_id = ?
                    WHERE principal = ? AND endpoint = 'incident-create' AND key = ?
                    """, result.incidentId(), principal, key);
        }
        return result;
    }

    private record FollowupFingerprint(UUID incidentId, String question, String modelConfigId) {}

    public record Followup(@NotBlank @Size(max = 2000) String question, @Size(max = 64) String modelConfigId) {}

    @Transactional
    public Accepted followup(UUID incident, Followup request, String principal, String key) {
        if (key == null || !key.matches("[A-Za-z0-9._:-]{1,128}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid idempotency key");
        }
        String config;
        try {
            config = models.requireAllowed(request.modelConfigId());
        } catch (IllegalArgumentException invalid) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid model configuration");
        }
        var exists = db.queryForObject("SELECT EXISTS (SELECT 1 FROM incidents WHERE id=? AND mapping IS NOT NULL)", Boolean.class, incident);
        if (!Boolean.TRUE.equals(exists)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Incident not found");
        }
        UUID run = UUID.randomUUID();
        String hash = hash(new FollowupFingerprint(incident, request.question(), config));
        if (db.update("""
                INSERT INTO followup_requests (principal,key,payload_hash,investigation_id)
                VALUES (?,?,?,?) ON CONFLICT DO NOTHING
                """, principal, key, hash, run) == 0) {
            var stored = db.queryForMap("SELECT payload_hash,investigation_id FROM followup_requests WHERE principal=? AND key=?",
                    principal, key);
            requireMatch(hash, stored.get("payload_hash"));
            return new Accepted(incident, (UUID) stored.get("investigation_id"));
        }
        db.update("""
                INSERT INTO investigations (id,incident_id,initial_run,state,model_config_id,execution_mode,
                    prompt_version,followup_question)
                VALUES (?, ?, false, 'QUEUED', ?, ?, 'investigator-v2', ?)
                """, run, incident, config, models.mode(), Redact.text(request.question()));
        queuedEvent(incident, run);
        return new Accepted(incident, run);
    }

    @Transactional
    public Accepted alert(Request request, String source, Instant occurredAt, String envelopeHash) {
        validateWindow(request);
        int added = db.update("INSERT INTO inbox_events (source,event_id, payload_hash) VALUES (?,?,?) ON CONFLICT DO NOTHING",
                source, request.sourceEventId(), envelopeHash);
        if (added == 0) {
            requireMatch(envelopeHash, db.queryForObject(
                    "SELECT payload_hash FROM inbox_events WHERE source=? AND event_id = ?", String.class, source, request.sourceEventId()));
        }
        return persist(request, source, occurredAt, envelopeHash, UUID.randomUUID());
    }

    private Accepted persist(Request r, String source, Instant occurredAt, String hash, UUID id) {
        int added = db.update("""
                INSERT INTO incidents (id,source,source_event_id,service,environment,severity,summary,question,
                window_start,window_end,occurred_at,payload_hash,mapping) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,CAST(? AS jsonb))
                ON CONFLICT (source, source_event_id) DO NOTHING
                """, id, source, r.sourceEventId(), r.service(), r.environment(), r.severity(), Redact.text(r.summary()), Redact.text(r.question()),
                Timestamp.from(r.windowStart()), Timestamp.from(r.windowEnd()), Timestamp.from(occurredAt), hash, encode(registry.require(r.service(),r.environment())));
        if (added == 0) {
            var previous = db.queryForMap("SELECT id, payload_hash FROM incidents WHERE source = ? AND source_event_id = ?",
                    source, r.sourceEventId());
            requireMatch(hash, previous.get("payload_hash"));
            return accepted((UUID) previous.get("id"));
        }
        UUID run = UUID.randomUUID();
        db.update("""
                INSERT INTO investigations (id,incident_id,state,model_config_id,execution_mode,prompt_version)
                VALUES (?,?,'QUEUED',?,?,'investigator-v2')
                """, run, id, models.requireAllowed(r.modelConfigId()), models.mode());
        queuedEvent(id, run);
        return new Accepted(id, run);
    }

    private void queuedEvent(UUID id, UUID run) {
        UUID eventId = UUID.randomUUID();
        db.update("""
                INSERT INTO outbox_events (id,incident_id,event_type,payload)
                VALUES (?,?,'InvestigationQueued',CAST(? AS jsonb))
                """, eventId, id, encode(Map.of("eventId", eventId, "eventType", "InvestigationQueued",
                "schemaVersion", 1, "occurredAt", Instant.now(), "source", "incident-copilot",
                "correlationId", id, "payload", Map.of("incidentId", id, "investigationId", run))));
    }

    public List<Map<String, Object>> list(int page, int size, String severity, String state) {
        if (severity != null && !severity.matches("LOW|MEDIUM|HIGH|CRITICAL") ||
                state != null && !state.matches("QUEUED|RUNNING|ANALYSIS_COMPLETE|WAITING_APPROVAL|READY_TO_EXECUTE|RECOVERING|VERIFYING|RESOLVED|ESCALATED|FAILED|CANCELLED")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid incident filter");
        }
        return db.queryForList("""
                SELECT n.id,n.service,n.environment,n.severity,n.summary,n.created_at,latest.state
                FROM incidents n LEFT JOIN LATERAL (
                    SELECT state FROM investigations i WHERE i.incident_id=n.id
                    ORDER BY i.created_at DESC,i.id DESC LIMIT 1
                ) latest ON true
                WHERE (CAST(? AS text) IS NULL OR n.severity=?) AND (CAST(? AS text) IS NULL OR latest.state=?)
                ORDER BY n.created_at DESC,n.id DESC LIMIT ? OFFSET ?
                """, severity, severity, state, state, size, (long) page * size);
    }

    public Accepted byEvent(UUID eventId) {
        var ids = db.queryForList("SELECT id FROM incidents WHERE source_event_id=? AND source LIKE 'kafka:gateway.%'",
                UUID.class,eventId);
        if (ids.size()!=1) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Event not yet consumed");
        return accepted(ids.getFirst());
    }

    public Map<String, Object> detail(UUID id) {
        var rows = db.queryForList("""
                SELECT id,mapping::text AS mapping, source, service, environment, severity, summary, question, window_start, window_end, created_at
                FROM incidents WHERE id = ?
                """, id);
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Incident not found");
        }
        var incident = rows.getFirst();
        incident.put("investigations", db.queryForList("""
                SELECT i.id, i.state, i.model_config_id, i.execution_mode, i.created_at, i.updated_at,
                       r.body::text AS report_body
                FROM investigations i
                LEFT JOIN reports r ON r.investigation_id=i.id AND r.version=1
                WHERE i.incident_id = ? ORDER BY i.created_at DESC
                """, id));
        return incident;
    }

    private Accepted accepted(UUID incident) {
        UUID run = db.queryForObject("SELECT id FROM investigations WHERE incident_id = ? AND initial_run",
                UUID.class, incident);
        return new Accepted(incident, run);
    }

    private void validateWindow(Request request) {
        try {
            registry.require(request.service(), request.environment());
        } catch (IllegalArgumentException invalid) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown service scope");
        }
        Duration duration = Duration.between(request.windowStart(), request.windowEnd());
        if (duration.isZero() || duration.isNegative() || duration.compareTo(Duration.ofHours(24)) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Incident window must be within 24 hours");
        }
    }

    private void requireMatch(String hash, Object existing) {
        if (!hash.equals(existing)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Identity already used for different content");
        }
    }

    String hash(Object value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(json.writeValueAsBytes(value)));
        } catch (JsonProcessingException | NoSuchAlgorithmException exception) {
            throw new IllegalStateException("Could not hash intake content", exception);
        }
    }

    String encode(Object value) {
        try {
            return json.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not encode lifecycle event", exception);
        }
    }
}
