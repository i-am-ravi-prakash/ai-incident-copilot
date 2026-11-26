package com.ravi.incidentcopilot.copilot.remediation;

import static com.ravi.incidentcopilot.contracts.SimulatorContract.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ravi.incidentcopilot.copilot.agent.AgentTools;
import java.io.IOException;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

@Component
class RecoveryWorker {
    private final JdbcTemplate db;
    private final ObjectMapper json;
    private final AgentTools telemetry;
    private final RestClient simulator;
    private final TransactionTemplate transaction;

    RecoveryWorker(JdbcTemplate db, ObjectMapper json, AgentTools telemetry, PlatformTransactionManager tx,
                   @Value("${SIMULATOR_URL:http://127.0.0.1:8082}") String url,
                   @Value("${SIMULATOR_EXECUTOR_TOKEN}") String token) {
        if (token.length() < 32) {
            throw new IllegalArgumentException("Configure an executor token of at least 32 characters");
        }
        this.db = db;
        this.json = json;
        this.telemetry = telemetry;
        this.transaction = new TransactionTemplate(tx);
        var http = new SimpleClientHttpRequestFactory();
        http.setConnectTimeout(Duration.ofSeconds(2));
        http.setReadTimeout(Duration.ofSeconds(4));
        this.simulator = RestClient.builder().requestFactory(http).baseUrl(url)
                .defaultHeader("Authorization", "Bearer " + token).build();
    }

    record Work(UUID id, UUID proposal, UUID investigation, Action action, long revision, String hash,
                String phase, Instant started, Instant verification, String baseline, String observations, long fence) {}
    record Sample(Instant capturedAt, long completed, long timeouts, long lag, boolean available) {}

    @Scheduled(fixedDelay = 750)
    void advance() {
        var claimed = db.query("""
                WITH next AS (
                    SELECT id FROM action_executions WHERE phase IN ('BASELINE','REMOTE','VERIFYING')
                    AND next_attempt_at<=now() ORDER BY next_attempt_at FOR UPDATE SKIP LOCKED LIMIT 1
                ), claimed AS (
                    UPDATE action_executions e SET fence=fence+1,next_attempt_at=now()+interval '45 seconds'
                    FROM next WHERE e.id=next.id RETURNING e.*
                )
                SELECT e.id,e.proposal_id,p.investigation_id,p.action_type,p.expected_revision,e.request_hash,e.phase,
                       e.started_at,e.verification_started_at,e.baseline::text,e.observations::text,e.fence
                FROM claimed e JOIN action_proposals p ON p.id=e.proposal_id
                """, (row, index) -> {
            Timestamp verification = row.getTimestamp(9);
            return new Work(row.getObject(1, UUID.class), row.getObject(2, UUID.class), row.getObject(3, UUID.class),
                    Action.valueOf(row.getString(4)), row.getLong(5), row.getString(6), row.getString(7),
                    row.getTimestamp(8).toInstant(), verification == null ? null : verification.toInstant(),
                    row.getString(10), row.getString(11), row.getLong(12));
        });
        for (Work work : claimed) {
            try {
                if (Duration.between(work.started(), Instant.now()).toSeconds() > 180) {
                    terminal(work, false, "RECOVERY_DEADLINE");
                } else {
                    switch (work.phase()) {
                        case "BASELINE" -> baseline(work);
                        case "REMOTE" -> reconcile(work);
                        case "VERIFYING" -> verify(work);
                        default -> throw new IllegalStateException("Unknown execution phase");
                    }
                }
            } catch (HttpClientErrorException.Conflict stale) {
                terminal(work, false, "STALE_OR_CONFLICTING_OPERATION");
            } catch (HttpClientErrorException rejected) {
                terminal(work, false, "OPERATION_REJECTED");
            } catch (RuntimeException | IOException unavailable) {
                retry(work, "DEPENDENCY_UNAVAILABLE", 3);
            }
        }
    }

    private void baseline(Work work) throws IOException {
        Instant end = Instant.now();
        Sample sample = sample(work.action(), end.minusSeconds(10), end);
        if (!sample.available()) {
            retry(work, "BASELINE_UNAVAILABLE", 3);
            return;
        }
        db.update("""
                UPDATE action_executions SET phase='REMOTE',baseline=CAST(? AS jsonb),next_attempt_at=now(),updated_at=now()
                WHERE id=? AND fence=?
                """, json.writeValueAsString(sample), work.id(), work.fence());
    }

    private void reconcile(Work work) {
        JsonNode remote;
        try {
            remote = simulator.get().uri("/internal/v1/operations/{id}", work.id()).retrieve().body(JsonNode.class);
        } catch (HttpClientErrorException.NotFound absent) {
            boolean approved = Boolean.TRUE.equals(db.queryForObject("""
                    SELECT EXISTS (SELECT 1 FROM approvals WHERE proposal_id=? AND decision='APPROVED' AND expires_at>now())
                    """, Boolean.class, work.proposal()));
            if (!approved) {
                terminal(work, false, "APPROVAL_EXPIRED_BEFORE_ACCEPTANCE");
                return;
            }
            remote = simulator.post().uri("/internal/v1/operations")
                    .body(new Operation(work.id(), work.action(), work.revision(), work.hash()))
                    .retrieve().body(JsonNode.class);
        }
        if (remote == null || !work.id().toString().equals(remote.path("id").asText())
                || !work.hash().equals(remote.path("request_hash").asText())) {
            retry(work, "INVALID_REMOTE_RESULT", 3);
            return;
        }
        String status = remote.path("state").asText();
        if ("SUPERSEDED".equals(status)) {
            terminal(work, false, "OPERATION_SUPERSEDED");
            return;
        }
        if (!"APPLIED".equals(status)) {
            retry(work, "REMOTE_PENDING", 2);
            return;
        }
        String accepted = remote.toString();
        transaction.executeWithoutResult(tx -> {
            if (db.update("""
                    UPDATE action_executions SET phase='VERIFYING',remote_result=CAST(? AS jsonb),
                    verification_started_at=now(),next_attempt_at=now(),updated_at=now(),failure_code=NULL
                    WHERE id=? AND fence=?
                    """, accepted, work.id(), work.fence()) == 1) {
                updateInvestigation(work, "VERIFYING");
            }
        });
    }

    private void verify(Work work) throws IOException {
        Instant end = Instant.now();
        Sample current = sample(work.action(), work.verification(), end);
        var samples = json.readerForListOf(Sample.class).<java.util.List<Sample>>readValue(work.observations());
        var updated = new java.util.ArrayList<>(samples);
        updated.add(current);
        boolean recorded = db.update("""
                UPDATE action_executions SET observations=CAST(? AS jsonb),next_attempt_at=now()+interval '5 seconds',
                updated_at=now() WHERE id=? AND fence=?
                """, json.writeValueAsString(updated), work.id(), work.fence()) == 1;
        if (!recorded || updated.size() < 3) {
            return;
        }
        var baseline = json.readValue(work.baseline(), Sample.class);
        if (passes(baseline, updated)) {
            terminal(work, true, null);
        } else if (Duration.between(work.verification(), end).toSeconds() >= 30) {
            terminal(work, false, "VERIFICATION_DID_NOT_PASS");
        }
    }

    static boolean passes(Sample baseline, java.util.List<Sample> samples) {
        if (samples.size() < 3 || !baseline.available() || samples.stream().anyMatch(sample -> !sample.available())) {
            return false;
        }
        Sample first = samples.getFirst();
        Sample last = samples.getLast();
        return Duration.between(first.capturedAt(), last.capturedAt()).toSeconds() >= 10
                && last.completed() > first.completed() && last.timeouts() == 0
                && (baseline.lag() == 0 ? last.lag() == 0 : last.lag() < baseline.lag());
    }

    private Sample sample(Action action, Instant from, Instant to) throws IOException {
        if (!from.isBefore(to)) {
            return new Sample(to, 0, 0, 0, false);
        }
        JsonNode empty = json.createObjectNode();
        var pool = telemetry.invoke("ops_get_database_metrics", empty, from, to);
        var lag = telemetry.invoke("ops_get_consumer_lag", empty, from, to).path("values");
        var timeouts = action == Action.RESTORE_DB_POOL ? pool.at("/values/window/acquisition_timeouts")
                : telemetry.invoke("ops_get_downstream_metrics", empty, from, to).at("/values/timeouts");
        var completed = pool.at("/values/window/completed");
        if (!timeouts.isIntegralNumber() || !completed.isIntegralNumber() || !lag.isArray() || lag.isEmpty()) {
            return new Sample(to, 0, 0, 0, false);
        }
        long totalLag = 0;
        for (var partition : lag) {
            if (!partition.path("lag").isIntegralNumber()) {
                return new Sample(to, 0, 0, 0, false);
            }
            totalLag += partition.get("lag").asLong();
        }
        return new Sample(to, completed.asLong(), timeouts.asLong(), totalLag, true);
    }

    private void retry(Work work, String reason, int seconds) {
        db.update("""
                UPDATE action_executions SET next_attempt_at=now()+(? * interval '1 second'),
                failure_code=?,updated_at=now() WHERE id=? AND fence=?
                """, seconds, reason, work.id(), work.fence());
    }

    private void terminal(Work work, boolean resolved, String reason) {
        String state = resolved ? "RESOLVED" : "ESCALATED";
        transaction.executeWithoutResult(tx -> {
            if (db.update("""
                    UPDATE action_executions SET phase=?,failure_code=?,updated_at=now() WHERE id=? AND fence=?
                    """, state, reason, work.id(), work.fence()) == 1) {
                updateInvestigation(work, state);
            }
        });
    }

    private void updateInvestigation(Work work, String state) {
        db.update("UPDATE investigations SET state=?,updated_at=now() WHERE id=? AND state IN ('RECOVERING','VERIFYING')",
                state, work.investigation());
    }
}
