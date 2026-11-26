package com.ravi.incidentcopilot.simulator;

import static com.ravi.incidentcopilot.contracts.SimulatorContract.*;

import com.ravi.incidentcopilot.contracts.EventEnvelope;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import jakarta.annotation.PreDestroy;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/internal/v1")
class SimulatorEndpoints {
    private final PaymentWorkload workload;
    private final SimulatorSettings settings;
    private final JdbcTemplate db;
    private final KafkaLag lag;
    private final String controlToken;
    private final String telemetryToken;
    private final String executorToken;
    private final ThreadPoolExecutor load = new ThreadPoolExecutor(1, 1, 0, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(1));

    SimulatorEndpoints(PaymentWorkload workload, SimulatorSettings settings, JdbcTemplate db, KafkaLag lag,
            @Value("${SIMULATOR_CONTROL_TOKEN}") String controlToken,
            @Value("${SIMULATOR_TELEMETRY_TOKEN}") String telemetryToken,
            @Value("${SIMULATOR_EXECUTOR_TOKEN}") String executorToken) {
        if (List.of(controlToken, telemetryToken, executorToken).stream().anyMatch(token -> token.length() < 32)
                || controlToken.equals(telemetryToken) || controlToken.equals(executorToken)
                || telemetryToken.equals(executorToken)) {
            throw new IllegalArgumentException("Configure distinct simulator tokens of at least 32 characters");
        }
        this.workload = workload;
        this.settings = settings;
        this.db = db;
        this.lag = lag;
        this.controlToken = controlToken;
        this.telemetryToken = telemetryToken;
        this.executorToken = executorToken;
    }

    record Load(int count, int intervalMs) {}
    record Scenario(String name) {}

    @PostMapping("/control/load")
    @ResponseStatus(HttpStatus.ACCEPTED)
    Map<String, Object> load(@RequestHeader(name = "Authorization", required = false) String authorization,
            @RequestBody Load request) {
        authorize(authorization, controlToken);
        if (request.count() < 1 || request.count() > 120 || request.intervalMs() < 50 || request.intervalMs() > 500) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid load bounds");
        }
        UUID batch = UUID.randomUUID();
        try {
            load.execute(() -> {
                try {
                    for (int i = 0; i < request.count(); i++) {
                        UUID id = UUID.randomUUID();
                        workload.send(PAYMENT_TOPIC, id.toString(), new Payment(id, 100 + i, 1));
                        Thread.sleep(request.intervalMs());
                    }
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                } catch (RuntimeException failure) {
                    LoggerFactory.getLogger(getClass()).warn("Synthetic load publication failed for batch {}", batch);
                }
            });
        } catch (java.util.concurrent.RejectedExecutionException busy) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Load generator busy");
        }
        return Map.of("batchId", batch, "requestedCount", request.count());
    }

    @PostMapping("/control/scenarios")
    Map<String, Object> scenario(@RequestHeader(name = "Authorization", required = false) String authorization,
            @RequestBody Scenario request) {
        authorize(authorization, controlToken);
        if (request.name() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Missing scenario");
        }
        var desired = settings.scenario(request.name());
        if ("poison-message".equals(request.name())) {
            UUID id = UUID.randomUUID();
            workload.send(PAYMENT_TOPIC, id.toString(), new Payment(id, 100, 99));
        }
        return Map.of("revision", desired.revision());
    }

    @PostMapping("/control/alerts")
    Map<String, Object> alert(@RequestHeader(name = "Authorization", required = false) String authorization) {
        authorize(authorization, controlToken);
        UUID id = UUID.randomUUID();
        Instant now = Instant.now();
        workload.send(ALERTS, "payment-service/local", new EventEnvelope<>(id, "AlertRaised", 1, now,
                "payment-monitor", id.toString(), new Alert("payment-service", "local", "HIGH",
                "Investigate a synthetic payment processing alert", now.minusSeconds(120), now)));
        return Map.of("eventId", id);
    }

    @PostMapping("/operations")
    @ResponseStatus(HttpStatus.ACCEPTED)
    Map<String, Object> operation(@RequestHeader(name = "Authorization", required = false) String authorization,
            @RequestBody Operation operation) {
        authorize(authorization, executorToken);
        return settings.accept(operation);
    }

    @GetMapping("/operations/{id}")
    Map<String, Object> operation(@RequestHeader(name = "Authorization", required = false) String authorization,
            @PathVariable UUID id) {
        authorize(authorization, executorToken);
        var record = settings.existing(id);
        if (record == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Operation not found");
        }
        return record;
    }

    @GetMapping("/telemetry/{kind}")
    Map<String, Object> telemetry(@RequestHeader(name = "Authorization", required = false) String authorization,
            @PathVariable String kind, @RequestParam(defaultValue = "payment-service") String service,
            @RequestParam(defaultValue = "local") String environment,
            @RequestParam(required = false) Instant from, @RequestParam(required = false) Instant to,
            @RequestParam(defaultValue = "20") int limit) {
        authorize(authorization, telemetryToken);
        if (!"payment-service".equals(service) || !"local".equals(environment)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Scope denied");
        }
        Instant end = to == null ? Instant.now() : to;
        Instant start = from == null ? end.minusSeconds(120) : from;
        if (!start.isBefore(end) || start.plusSeconds(86400).isBefore(end) || limit < 1 || limit > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid telemetry bounds");
        }
        Timestamp since = Timestamp.from(start);
        Timestamp until = Timestamp.from(end);
        Object values = switch (kind) {
            case "logs" -> observations(since, until, limit, false);
            case "dead-letters" -> observations(since, until, Math.min(20, limit), true);
            case "lag" -> lag.read();
            case "database" -> Map.of("pool", workload.poolMetrics(), "window", db.queryForMap("""
                    SELECT (SELECT count(*) FROM processed_payments WHERE completed_at BETWEEN ? AND ?) AS completed,
                    (SELECT count(*) FROM payment_observations WHERE observed_at BETWEEN ? AND ?
                        AND code = 'DB_CONNECTION_ACQUIRE_TIMEOUT') AS acquisition_timeouts
                    """, since, until, since, until));
            case "downstream" -> db.queryForMap("""
                    SELECT count(*) FILTER (WHERE code = 'GATEWAY_TIMEOUT') AS timeouts,
                    max(duration_ms) FILTER (WHERE code = 'GATEWAY_TIMEOUT') AS max_timeout_duration_ms
                    FROM payment_observations WHERE observed_at BETWEEN ? AND ?
                    """, since, until);
            case "deployments" -> db.queryForList("""
                    SELECT revision, held_connections, gateway_delay_ms, changed_at FROM configuration_history
                    WHERE changed_at BETWEEN ? AND ? ORDER BY changed_at DESC LIMIT ?
                    """, since, until, limit);
            default -> throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown telemetry source");
        };
        return Map.of("service", service, "environment", environment, "capturedAt", Instant.now(),
                "windowStart", start, "windowEnd", end, "origin", "MEASURED_SYNTHETIC", "values", values);
    }

    private List<Map<String, Object>> observations(Timestamp from, Timestamp to, int limit, boolean deadLetter) {
        return db.queryForList("""
                SELECT id, observed_at, level, code, correlation_id, duration_ms, kafka_partition, kafka_offset
                FROM payment_observations WHERE observed_at BETWEEN ? AND ?
                    AND (NOT ? OR code = 'PAYMENT_DEAD_LETTERED')
                ORDER BY observed_at DESC, id LIMIT ?
                """, from, to, deadLetter, limit);
    }

    private static void authorize(String authorization, String token) {
        if (authorization == null || !MessageDigest.isEqual(authorization.getBytes(StandardCharsets.UTF_8),
                ("Bearer " + token).getBytes(StandardCharsets.UTF_8))) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Valid service token required");
        }
    }

    @PreDestroy
    void shutdownLoad() {
        load.shutdownNow();
    }
}
