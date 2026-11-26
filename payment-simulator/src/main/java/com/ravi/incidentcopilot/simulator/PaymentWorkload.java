package com.ravi.incidentcopilot.simulator;

import static com.ravi.incidentcopilot.contracts.SimulatorContract.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import jakarta.annotation.PreDestroy;
import java.sql.Connection;
import java.sql.SQLTransientConnectionException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.boot.autoconfigure.jdbc.DataSourceProperties;
import org.springframework.context.annotation.DependsOn;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
@DependsOn("flywayInitializer")
class PaymentWorkload {
    private final JdbcTemplate control;
    private final KafkaTemplate<String, String> kafka;
    private final ObjectMapper json;
    private final HikariDataSource pool;
    private final ArrayList<Connection> held = new ArrayList<>(2);
    private final java.util.concurrent.ExecutorService gateway = Executors.newSingleThreadExecutor();
    private volatile long appliedRevision = -1;
    private volatile int delayMs;

    PaymentWorkload(JdbcTemplate control, KafkaTemplate<String, String> kafka, ObjectMapper json,
            DataSourceProperties ds) {
        this.control = control;
        this.kafka = kafka;
        this.json = json;
        var configuration = new HikariConfig();
        configuration.setJdbcUrl(ds.determineUrl());
        configuration.setUsername(ds.determineUsername());
        configuration.setPassword(ds.determinePassword());
        configuration.setMaximumPoolSize(2);
        configuration.setConnectionTimeout(300);
        configuration.setPoolName("payment-processing");
        pool = new HikariDataSource(configuration);
    }

    @KafkaListener(topics = PAYMENT_TOPIC)
    void process(ConsumerRecord<String, String> record) throws Exception {
        long start = System.nanoTime();
        Payment payment;
        try {
            if (record.value() == null || record.value().length() > 2048) {
                throw new IllegalArgumentException("Invalid payment");
            }
            payment = json.readValue(record.value(), Payment.class);
            if (payment == null || payment.id() == null || payment.schemaVersion() != 1
                    || payment.amountCents() < 1 || payment.amountCents() > 100000) {
                throw new IllegalArgumentException("Unsupported payment");
            }
        } catch (com.fasterxml.jackson.core.JsonProcessingException | IllegalArgumentException invalid) {
            observe(record, "WARN", "INVALID_PAYMENT_EVENT", elapsed(start));
            throw new IllegalArgumentException("Invalid payment event");
        }
        try (var connection = pool.getConnection()) {
            try (var query = connection.prepareStatement("SELECT 1 FROM processed_payments WHERE id = ?")) {
                query.setObject(1, payment.id());
                try (var rows = query.executeQuery()) {
                    if (rows.next()) {
                        return;
                    }
                }
            }
            int delay = delayMs;
            var response = gateway.submit(() -> {
                Thread.sleep(delay);
                return true;
            });
            try {
                response.get(200, TimeUnit.MILLISECONDS);
            } catch (TimeoutException error) {
                response.cancel(true);
                observe(record, "ERROR", "GATEWAY_TIMEOUT", elapsed(start));
                throw new RetriablePayment();
            }
            try (var insert = connection.prepareStatement("""
                    INSERT INTO processed_payments (id,amount_cents,duration_ms) VALUES (?,?,?)
                    ON CONFLICT DO NOTHING
                    """)) {
                insert.setObject(1, payment.id());
                insert.setInt(2, payment.amountCents());
                insert.setLong(3, elapsed(start));
                insert.executeUpdate();
            }
        } catch (SQLTransientConnectionException error) {
            observe(record, "ERROR", "DB_CONNECTION_ACQUIRE_TIMEOUT", elapsed(start));
            throw new RetriablePayment();
        }
    }

    synchronized void converge(long revision, int count, int delay) throws java.sql.SQLException {
        if (revision < appliedRevision) {
            return;
        }
        while (held.size() > count) {
            held.removeLast().close();
        }
        while (held.size() < count) {
            held.add(pool.getConnection());
        }
        delayMs = delay;
        appliedRevision = revision;
    }

    long appliedRevision() {
        return appliedRevision;
    }

    Map<String, Object> poolMetrics() {
        var mx = pool.getHikariPoolMXBean();
        return Map.of("activeConnections", mx.getActiveConnections(), "idleConnections", mx.getIdleConnections(),
                "pendingThreads", mx.getThreadsAwaitingConnection(), "capacity", pool.getMaximumPoolSize(),
                "capturedAt", Instant.now());
    }

    void deadLetter(ConsumerRecord<?, ?> record) {
        var details = Map.of("topic", record.topic(), "partition", record.partition(),
                "offset", record.offset(), "code", "PROCESSING_ATTEMPTS_EXHAUSTED");
        send(PAYMENT_DLT, record.topic() + ":" + record.partition() + ":" + record.offset(), details);
        observe(record, "ERROR", "PAYMENT_DEAD_LETTERED", 0);
    }

    void send(String topic, String key, Object body) {
        try {
            kafka.send(topic, key, json.writeValueAsString(body)).get(10, TimeUnit.SECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Publication interrupted");
        } catch (ExecutionException | TimeoutException | com.fasterxml.jackson.core.JsonProcessingException error) {
            throw new IllegalStateException("Publication failed");
        }
    }

    private void observe(ConsumerRecord<?, ?> record, String level, String code, long millis) {
        control.update("""
                INSERT INTO payment_observations (id,level,code,correlation_id,duration_ms,kafka_partition,kafka_offset)
                VALUES (?,?,?,?,?,?,?) ON CONFLICT DO NOTHING
                """, UUID.randomUUID(), level, code, record.topic() + ":" + record.partition() + ":" + record.offset(),
                millis, record.partition(), record.offset());
    }

    private static long elapsed(long start) {
        return Duration.ofNanos(System.nanoTime() - start).toMillis();
    }

    @PreDestroy
    void close() {
        gateway.shutdownNow();
        pool.close();
    }

    static final class RetriablePayment extends RuntimeException {
        RetriablePayment() {
            super("Transient synthetic payment dependency failure");
        }
    }
}
