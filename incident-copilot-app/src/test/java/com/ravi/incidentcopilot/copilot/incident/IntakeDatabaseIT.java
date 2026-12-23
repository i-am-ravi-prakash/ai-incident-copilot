package com.ravi.incidentcopilot.copilot.incident;

import com.ravi.incidentcopilot.copilot.knowledge.KnowledgeStore;
import com.ravi.incidentcopilot.copilot.remediation.RecoveryService;
import com.ravi.incidentcopilot.contracts.SimulatorContract.Action;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.sql.DriverManager;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.annotation.DirtiesContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.utility.DockerImageName;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
class IntakeDatabaseIT {
    private static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>(
            DockerImageName.parse("pgvector/pgvector:0.8.1-pg17").asCompatibleSubstituteFor("postgres"));
    private static final KafkaContainer KAFKA = new KafkaContainer(DockerImageName.parse("apache/kafka:3.9.1"));

    private static HttpServer remoteSimulator;
    private static final Map<UUID, String> ACCEPTED = new ConcurrentHashMap<>();
    private static final AtomicInteger POSTS = new AtomicInteger();

    @Autowired IncidentIntake intake;
    @Autowired JdbcTemplate db;
    @Autowired KafkaTemplate<String, String> kafka;
    @Autowired KnowledgeStore knowledge;
    @Autowired RecoveryService recovery;
    @Autowired org.springframework.transaction.PlatformTransactionManager transactions;

    @DynamicPropertySource
    static void infrastructure(DynamicPropertyRegistry registry) throws Exception {
        POSTGRES.start();
        KAFKA.start();
        remoteSimulator = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        remoteSimulator.createContext("/internal/v1/operations", exchange -> {
            try (exchange) {
                if ("POST".equals(exchange.getRequestMethod())) {
                    var operation = new ObjectMapper().readTree(exchange.getRequestBody());
                    UUID id = UUID.fromString(operation.path("id").asText());
                    ACCEPTED.putIfAbsent(id, operation.path("hash").asText());
                    POSTS.incrementAndGet();
                    // Deliberately withhold the response beyond the executor's read timeout.
                    try {
                        Thread.sleep(4500);
                    } catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                    }
                    return;
                }
                String path = exchange.getRequestURI().getPath();
                UUID id = UUID.fromString(path.substring(path.lastIndexOf('/') + 1));
                String hash = ACCEPTED.get(id);
                if (hash == null) {
                    exchange.sendResponseHeaders(404, -1);
                } else {
                    byte[] response = new ObjectMapper().writeValueAsBytes(Map.of(
                            "id", id, "request_hash", hash, "state", "APPLIED"));
                    exchange.getResponseHeaders().set("Content-Type", "application/json");
                    exchange.sendResponseHeaders(200, response.length);
                    exchange.getResponseBody().write(response);
                }
            }
        });
        remoteSimulator.start();
        try (var connection = DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
             var statement = connection.createStatement()) {
            statement.execute("CREATE EXTENSION IF NOT EXISTS vector");
        }
        registry.add("COPILOT_DB_URL", POSTGRES::getJdbcUrl);
        registry.add("COPILOT_DB_USER", POSTGRES::getUsername);
        registry.add("COPILOT_DB_PASSWORD", POSTGRES::getPassword);
        registry.add("KAFKA_BOOTSTRAP_SERVERS", KAFKA::getBootstrapServers);
        registry.add("OPS_MCP_TOKEN", () -> "mcp-test-placeholder-aaaaaaaaaaaaaaa");
        registry.add("SIMULATOR_URL", () -> "http://127.0.0.1:" + remoteSimulator.getAddress().getPort());
        registry.add("SIMULATOR_EXECUTOR_TOKEN", () -> "executor-test-placeholder-bbbbbbbb");
        registry.add("API_VIEWER_TOKEN", () -> "viewer-test-placeholder-ccccccccccc");
        registry.add("API_OPERATOR_TOKEN", () -> "operator-test-placeholder-dddddddd");
        registry.add("UI_VIEWER_PASSWORD", () -> "test-ui-viewer");
        registry.add("UI_OPERATOR_PASSWORD", () -> "test-ui-operator");
    }

    // Close external dependencies only after Spring has stopped scheduled work and Kafka listeners.
    @TestConfiguration(proxyBeanMethods = false)
    static class Teardown {
        @Bean
        DisposableBean testInfrastructure() {
            return () -> {
                if (remoteSimulator != null) {
                    remoteSimulator.stop(0);
                }
                KAFKA.stop();
                POSTGRES.stop();
            };
        }
    }

    @Test
    void manualIdentityAndKeyReuseAreTransactional() {
        UUID id = UUID.randomUUID();
        Instant now = Instant.now();
        var request = new IncidentIntake.Request(id, "payment-service", "local", "HIGH", "Lag increased",
                "Investigate lag", now.minusSeconds(60), now, null, "manual");
        var first = intake.manual(request, "operator", "first");
        assertThat(intake.manual(request, "operator", "first")).isEqualTo(first);
        assertThat(intake.manual(request, "operator", "second")).isEqualTo(first);
        assertThat(db.queryForObject("SELECT count(*) FROM investigations WHERE incident_id=?", Integer.class,
                first.incidentId())).isEqualTo(1);
        var changed = new IncidentIntake.Request(id, "payment-service", "local", "HIGH", "Different input",
                "Investigate lag", now.minusSeconds(60), now, null, "manual");
        assertThatThrownBy(() -> intake.manual(changed, "operator", "first"))
                .isInstanceOf(org.springframework.web.server.ResponseStatusException.class);
    }

    @Test
    void kafkaRedeliveryCreatesOneInvestigationAndConflictingContentIsRejected() throws Exception {
        UUID id = UUID.randomUUID();
        Instant now = Instant.now();
        String payload = intake.encode(Map.of("eventId", id, "eventType", "AlertRaised", "schemaVersion", 1,
                "occurredAt", now, "correlationId", id, "source", "payment-monitor",
                "payload", Map.of("service", "payment-service", "environment", "local", "severity", "HIGH",
                        "summary", "Lag grew", "windowStart", now.minusSeconds(60), "windowEnd", now)));
        kafka.send("ops.alerts.v1", "payment-service/local", payload).get(10, TimeUnit.SECONDS);
        kafka.send("ops.alerts.v1", "payment-service/local", payload).get(10, TimeUnit.SECONDS);
        kafka.send("ops.alerts.v1", "payment-service/local", payload.replace("Lag grew", "Different event"))
                .get(10, TimeUnit.SECONDS);
        await().atMost(Duration.ofSeconds(25)).untilAsserted(() -> {
            assertThat(db.queryForObject("SELECT count(*) FROM inbox_events WHERE event_id=?", Integer.class, id))
                    .isEqualTo(1);
            assertThat(db.queryForObject("""
                    SELECT count(*) FROM investigations i JOIN incidents n ON n.id=i.incident_id
                    WHERE n.source_event_id=?
                    """, Integer.class, id)).isEqualTo(1);
            assertThat(db.queryForObject("""
                    SELECT count(*) FROM outbox_events o JOIN incidents n ON n.id=o.incident_id
                    WHERE n.source_event_id=? AND o.published_at IS NOT NULL
                    """, Integer.class, id)).isEqualTo(1);
        });
    }
    @Test
    void knowledgeOnlySearchesPublishedVersionAndKeepsPriorSourceResolvable() {
        String source = "pool-reindex";
        var old = new KnowledgeStore.Input(source, "Pool runbook", "RUNBOOK", "# Pool\nold_acquisition_marker");
        UUID first = knowledge.enqueue(old);
        assertThat(knowledge.enqueue(old)).isEqualTo(first);
        await().atMost(Duration.ofSeconds(15)).untilAsserted(() ->
                assertThat(knowledge.job(first)).containsEntry("state", "COMPLETE"));
        var published = knowledge.job(first);
        UUID doc = (UUID) published.get("document_id");
        UUID oldVersion = (UUID) published.get("version_id");
        var updated = new KnowledgeStore.Input(source, "Pool runbook", "RUNBOOK", "# Pool\nnew_acquisition_marker");
        UUID next = knowledge.enqueue(updated);
        await().atMost(Duration.ofSeconds(15)).untilAsserted(() ->
                assertThat(knowledge.job(next)).containsEntry("state", "COMPLETE"));
        UUID newVersion = (UUID) knowledge.job(next).get("version_id");
        assertThat(newVersion).isNotEqualTo(oldVersion);
        assertThat(knowledge.version(doc, oldVersion)).containsEntry("content", old.content());
        String prose = "why new_acquisition_marker missingterm";
        assertThat(knowledge.search(prose, KnowledgeStore.Strategy.STRICT_HYBRID))
                .allSatisfy(hit -> assertThat(hit.lexicalRank()).isNull());
        assertThat(knowledge.search(prose, KnowledgeStore.Strategy.HYBRID))
                .anySatisfy(hit -> assertThat(hit.lexicalRank()).isEqualTo(1));
        assertThat(knowledge.search("new_acquisition_marker", false)).isNotEmpty()
                .allSatisfy(hit -> assertThat(hit.versionId()).isEqualTo(newVersion));
    }

    @Test
    void recoveryRejectsUnapprovedAndExpiredAndReusesOperationAcrossExecuteRequests() throws Exception {
        UUID ready = proposal();
        assertThatThrownBy(() -> recovery.queue(ready, new RecoveryService.Execute(1), "operator", "early"))
                .isInstanceOf(org.springframework.web.server.ResponseStatusException.class);
        recovery.decide(ready, new RecoveryService.Decision(1, "Reviewed evidence"), "operator", "approve-1", true);
        try (var executor = java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor()) {
            var first = executor.submit(() -> recovery.queue(ready, new RecoveryService.Execute(1), "operator", "run-1"));
            var duplicate = executor.submit(() -> recovery.queue(ready, new RecoveryService.Execute(1), "operator", "run-2"));
            assertThat(first.get(10, TimeUnit.SECONDS)).isEqualTo(duplicate.get(10, TimeUnit.SECONDS));
        }
        assertThat(db.queryForObject("SELECT count(*) FROM action_executions WHERE proposal_id=?", Integer.class, ready))
                .isEqualTo(1);

        UUID expired = proposal();
        recovery.decide(expired, new RecoveryService.Decision(1, "Reviewed earlier"), "operator", "approve-2", true);
        db.update("UPDATE approvals SET expires_at=now()-interval '1 second' WHERE proposal_id=?", expired);
        assertThatThrownBy(() -> recovery.queue(expired, new RecoveryService.Execute(1), "operator", "late"))
                .isInstanceOf(org.springframework.web.server.ResponseStatusException.class)
                .hasMessageContaining("Approval expired");
        assertThat(db.queryForObject("""
                SELECT state FROM investigations i JOIN action_proposals p ON p.investigation_id=i.id WHERE p.id=?
                """, String.class, expired)).isEqualTo("ESCALATED");
    }

    @Test
    void timeoutAfterRemoteAcceptanceReconcilesTheSameOperationId() {
        UUID proposed = proposal();
        recovery.decide(proposed, new RecoveryService.Decision(1, "Reviewed evidence"), "operator", "timeout-approval", true);
        int previousPosts = POSTS.get();
        var transaction = new org.springframework.transaction.support.TransactionTemplate(transactions);
        UUID operation = transaction.execute(status -> {
            UUID id = recovery.queue(proposed, new RecoveryService.Execute(1), "operator", "timeout-execute");
            db.update("""
                    UPDATE action_executions SET phase='REMOTE', baseline='{}'::jsonb WHERE id=?
                    """, id);
            return id;
        });
        await().atMost(Duration.ofSeconds(25)).untilAsserted(() -> {
            assertThat(recovery.execution(operation)).containsEntry("phase", "VERIFYING");
            assertThat(ACCEPTED).containsKey(operation);
            assertThat(POSTS.get() - previousPosts).isEqualTo(1);
        });
    }

    @Test
    void approvalAndRejectionCannotBothWin() throws Exception {
        UUID id = proposal();
        var start = new java.util.concurrent.CyclicBarrier(2);
        try (var executor = java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor()) {
            var approve = executor.submit(() -> decideOnce(id, true, start));
            var reject = executor.submit(() -> decideOnce(id, false, start));
            assertThat(approve.get(15, TimeUnit.SECONDS)).isNotEqualTo(reject.get(15, TimeUnit.SECONDS));
        }
        assertThat(db.queryForObject("SELECT count(*) FROM approvals WHERE proposal_id=?", Integer.class, id))
                .isEqualTo(1);
    }

    private boolean decideOnce(UUID id, boolean approve, java.util.concurrent.CyclicBarrier start) throws Exception {
        start.await(5, TimeUnit.SECONDS);
        try {
            recovery.decide(id, new RecoveryService.Decision(1, "Concurrent decision"),
                    "operator", "decision-" + id + approve, approve);
            return true;
        } catch (org.springframework.web.server.ResponseStatusException conflict) {
            assertThat(conflict.getStatusCode().value()).isEqualTo(409);
            return false;
        }
    }

    @Test
    void conflictingRemoteHashCannotAdvanceToVerification() {
        UUID id = proposal();
        recovery.decide(id, new RecoveryService.Decision(1, "Reviewed"), "operator", "hash-approval", true);
        var tx = new org.springframework.transaction.support.TransactionTemplate(transactions);
        UUID operation = tx.execute(status -> {
            UUID key = recovery.queue(id, new RecoveryService.Execute(1), "operator", "hash-execute");
            ACCEPTED.put(key, "unrelated-request");
            db.update("UPDATE action_executions SET phase='REMOTE',baseline='{}'::jsonb WHERE id=?", key);
            return key;
        });
        try {
            await().atMost(Duration.ofSeconds(15)).untilAsserted(() ->
                    assertThat(recovery.execution(operation)).containsEntry("phase", "REMOTE")
                            .containsEntry("failure_code", "INVALID_REMOTE_RESULT"));
        } finally {
            db.update("UPDATE action_executions SET next_attempt_at=now()+interval '1 day' WHERE id=?", operation);
        }
    }

    private UUID proposal() {
        UUID incident = UUID.randomUUID();
        UUID run = UUID.randomUUID();
        db.update("""
                INSERT INTO incidents (id,source,source_event_id,service,environment,severity,summary,question,
                    window_start,window_end,occurred_at,payload_hash)
                VALUES (?,'integration',?,'payment-service','local','HIGH','Pool','Investigate',
                    now()-interval '1 minute',now(),now(),'test')
                """, incident, UUID.randomUUID());
        db.update("""
                INSERT INTO investigations (id,incident_id,state,model_config_id,execution_mode,prompt_version)
                VALUES (?,?,'WAITING_APPROVAL','demo-investigator','demo','investigator-v1')
                """, run, incident);
        db.update("INSERT INTO reports (investigation_id,version,body) VALUES (?,1,'{}'::jsonb)", run);
        return recovery.recordProposal(run, Action.RESTORE_DB_POOL, 1, "Synthetic test proposal");
    }
}
