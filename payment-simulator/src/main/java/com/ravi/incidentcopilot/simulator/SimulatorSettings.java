package com.ravi.incidentcopilot.simulator;

import static com.ravi.incidentcopilot.contracts.SimulatorContract.*;

import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class SimulatorSettings {
    private final JdbcTemplate db;
    private final PaymentWorkload workload;

    SimulatorSettings(JdbcTemplate db, PaymentWorkload workload) {
        this.db = db;
        this.workload = workload;
    }

    record Settings(long revision, int heldConnections, int gatewayDelayMs) {}

    Settings read(boolean lock) {
        return db.queryForObject("""
                SELECT revision, held_connections, gateway_delay_ms FROM simulator_settings WHERE id = 1
                """ + (lock ? " FOR UPDATE" : ""), (row, index) ->
                new Settings(row.getLong(1), row.getInt(2), row.getInt(3)));
    }

    @Transactional
    public Settings scenario(String scenario) {
        Settings current = read(true);
        return switch (scenario) {
            case "db-pool" -> update(current, 2, 0);
            case "downstream-timeout" -> update(current, 0, 650);
            case "poison-message", "healthy" -> update(current, 0, 0);
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown scenario");
        };
    }

    @Transactional
    public Map<String, Object> accept(Operation request) {
        if (request.id() == null || request.action() == null || !operationHash(request).equals(request.hash())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid operation hash");
        }
        Settings current = read(true);
        var existing = existing(request.id());
        if (existing != null) {
            if (!request.hash().equals(existing.get("request_hash"))) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Operation ID reused");
            }
            return existing;
        }
        if (current.revision() != request.expectedRevision()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Unexpected configuration revision");
        }
        Settings next = switch (request.action()) {
            case RESTORE_DB_POOL -> update(current, 0, current.gatewayDelayMs());
            case RESTORE_GATEWAY -> update(current, current.heldConnections(), 0);
        };
        db.update("INSERT INTO simulator_operations (id,request_hash,action,revision) VALUES (?,?,?,?)",
                request.id(), request.hash(), request.action().name(), next.revision());
        return existing(request.id());
    }

    Map<String, Object> existing(UUID id) {
        var rows = db.queryForList("SELECT * FROM simulator_operations WHERE id = ?", id);
        if (rows.isEmpty()) {
            return null;
        }
        var row = rows.getFirst();
        long requested = ((Number) row.get("revision")).longValue();
        row.put("appliedRevision", workload.appliedRevision());
        row.put("state", workload.appliedRevision() == requested ? "APPLIED"
                : workload.appliedRevision() > requested ? "SUPERSEDED" : "ACCEPTED");
        return row;
    }

    private Settings update(Settings current, int held, int delay) {
        if (current.heldConnections() == held && current.gatewayDelayMs() == delay) {
            return current;
        }
        long revision = current.revision() + 1;
        db.update("UPDATE simulator_settings SET revision=?,held_connections=?,gateway_delay_ms=? WHERE id=1",
                revision, held, delay);
        db.update("INSERT INTO configuration_history (revision,held_connections,gateway_delay_ms) VALUES (?,?,?)",
                revision, held, delay);
        return new Settings(revision, held, delay);
    }

    @Scheduled(fixedDelay = 60000)
    void retainTelemetry() {
        db.update("""
                DELETE FROM payment_observations WHERE id IN (
                    SELECT id FROM payment_observations WHERE observed_at < now()-interval '7 days'
                    ORDER BY observed_at LIMIT 1000
                )
                """);
    }

    @Scheduled(fixedDelay = 500)
    void reconcile() throws java.sql.SQLException {
        Settings desired = read(false);
        workload.converge(desired.revision(), desired.heldConnections(), desired.gatewayDelayMs());
    }
}
