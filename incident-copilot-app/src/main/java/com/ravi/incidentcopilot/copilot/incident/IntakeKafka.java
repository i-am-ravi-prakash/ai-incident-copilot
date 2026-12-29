package com.ravi.incidentcopilot.copilot.incident;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validator;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.util.backoff.FixedBackOff;
import org.springframework.web.server.ResponseStatusException;

@Configuration(proxyBeanMethods = false)
class IntakeKafka {
    private final com.ravi.incidentcopilot.contracts.ServiceRegistry registry;
    private final IncidentIntake intake;
    private final ObjectMapper json;
    private final Validator validator;
    private final JdbcTemplate db;
    private final KafkaTemplate<String, String> kafka;

    IntakeKafka(IncidentIntake intake, ObjectMapper json, Validator validator, JdbcTemplate db,
            KafkaTemplate<String, String> kafka, com.ravi.incidentcopilot.contracts.ServiceRegistry registry) {
        this.registry = registry;
        this.intake = intake;
        this.json = json;
        this.validator = validator;
        this.db = db;
        this.kafka = kafka;
    }

    @Bean NewTopic alerts() { return topic("ops.alerts.v1"); }
    @Bean NewTopic invalidAlerts() { return topic("ops.alerts.dlt.v1"); }
    @Bean NewTopic lifecycle() { return topic("ops.lifecycle.v1"); }

    private NewTopic topic(String name) {
        return TopicBuilder.name(name).partitions(3).replicas(1).build();
    }

    @Bean
    DefaultErrorHandler intakeErrors() {
        var handler = new DefaultErrorHandler((record, error) -> {
            var details = intake.encode(Map.of("topic", record.topic(), "partition", record.partition(),
                    "offset", record.offset(), "failureCode", "ALERT_PROCESSING_FAILED"));
            publish("ops.alerts.dlt.v1", null, details);
        }, new FixedBackOff(250, 2));
        handler.addNotRetryableExceptions(IllegalArgumentException.class, ResponseStatusException.class);
        return handler;
    }

    @KafkaListener(topics = "ops.alerts.v1")
    void alert(String raw) {
        try {
            if (raw == null || raw.length() > 8192) {
                throw new IllegalArgumentException("Invalid alert length");
            }
            Envelope envelope = json.readValue(raw, Envelope.class);
            if (!"AlertRaised".equals(envelope.eventType()) || envelope.schemaVersion() != 1
                    || envelope.source() == null || !envelope.source().matches("[a-zA-Z0-9._-]{1,80}") || envelope.occurredAt() == null
                    || envelope.payload() == null) {
                throw new IllegalArgumentException("Invalid alert envelope");
            }
            Alert alert = envelope.payload();
            if (envelope.source().startsWith("gateway.") &&
                    !registry.require(alert.service(), alert.environment()).binding().equals(alert.binding())) {
                throw new IllegalArgumentException("Gateway scope changed");
            }
            var request = new IncidentIntake.Request(envelope.eventId(), alert.service(), alert.environment(),
                    alert.severity(), alert.summary(), alert.summary(), alert.windowStart(), alert.windowEnd(), null, null);
            if (!validator.validate(request).isEmpty()) {
                throw new IllegalArgumentException("Invalid alert payload");
            }
            intake.alert(request, "kafka:" + envelope.source(), envelope.occurredAt(), intake.hash(envelope));
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException("Invalid alert JSON");
        }
    }

    @Scheduled(fixedDelay = 2000)
    void relay() {
        var records = db.queryForList("""
                WITH pending AS (
                    SELECT id FROM outbox_events WHERE published_at IS NULL AND next_attempt_at <= now()
                    ORDER BY next_attempt_at, created_at FOR UPDATE SKIP LOCKED LIMIT 1
                )
                UPDATE outbox_events o SET attempts = attempts + 1,
                    next_attempt_at = now() + interval '30 seconds'
                FROM pending WHERE o.id = pending.id
                RETURNING o.id, o.incident_id, o.payload::text AS body
                """);
        for (var record : records) {
            publish("ops.lifecycle.v1", record.get("incident_id").toString(), record.get("body").toString());
            db.update("UPDATE outbox_events SET published_at = now() WHERE id = ? AND published_at IS NULL",
                    record.get("id"));
        }
    }

    private void publish(String topic, String key, String body) {
        try {
            kafka.send(topic, key, body).get(10, TimeUnit.SECONDS);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Kafka publication interrupted");
        } catch (java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException exception) {
            throw new IllegalStateException("Kafka publication failed");
        }
    }

    record Envelope(UUID eventId, String eventType, int schemaVersion, Instant occurredAt,
            String source, String correlationId, Alert payload) {}
    record Alert(String service, String environment, String severity, String summary,
            Instant windowStart, Instant windowEnd,
            @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
            String binding) {}
}
