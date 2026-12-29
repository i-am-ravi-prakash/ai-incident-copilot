package com.ravi.incidentcopilot.copilot.incident;

import com.ravi.incidentcopilot.copilot.knowledge.KnowledgeStore;
import java.sql.DriverManager;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.annotation.DirtiesContext;
import org.flywaydb.core.Flyway;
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
    @org.springframework.test.context.bean.override.convention.TestBean(methodName =
            "com.ravi.incidentcopilot.copilot.incident.TestScopes#registry")
    com.ravi.incidentcopilot.contracts.ServiceRegistry registry;

    private static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>(
            DockerImageName.parse("pgvector/pgvector:0.8.1-pg17").asCompatibleSubstituteFor("postgres"));
    private static final KafkaContainer KAFKA = new KafkaContainer(DockerImageName.parse("apache/kafka:3.9.1"));

    @Autowired IncidentIntake intake;
    @Autowired JdbcTemplate db;
    @Autowired KafkaTemplate<String, String> kafka;
    @Autowired KnowledgeStore knowledge;

    @DynamicPropertySource
    static void infrastructure(DynamicPropertyRegistry registry) throws Exception {
        POSTGRES.start();
        KAFKA.start();
        try (var connection = DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
             var statement = connection.createStatement()) {
            statement.execute("CREATE EXTENSION IF NOT EXISTS vector");
        }
        registry.add("COPILOT_DB_URL", POSTGRES::getJdbcUrl);
        registry.add("COPILOT_DB_USER", POSTGRES::getUsername);
        registry.add("COPILOT_DB_PASSWORD", POSTGRES::getPassword);
        registry.add("KAFKA_BOOTSTRAP_SERVERS", KAFKA::getBootstrapServers);
        registry.add("OPS_MCP_TOKEN", () -> "mcp-test-placeholder-aaaaaaaaaaaaaaa");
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
                KAFKA.stop();
                POSTGRES.stop();
            };
        }
    }

    @Test
    void upgradePreservesInboxEventsAndAllowsNewScopes() {
        var config = Flyway.configure()
                .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .defaultSchema("upgrade_test");
        config.target("7").load().migrate();
        var event = UUID.randomUUID();
        db.update("INSERT INTO upgrade_test.inbox_events(event_id, payload_hash) VALUES (?, 'original')", event);

        var current = config.target("latest").load();
        current.migrate();
        current.validate();
        assertThat(db.queryForObject("SELECT payload_hash FROM upgrade_test.inbox_events WHERE event_id=?",
                String.class, event)).isEqualTo("original");
        db.update("INSERT INTO upgrade_test.inbox_events(source, event_id, payload_hash) VALUES ('generic', ?, 'new')", event);
        assertThat(db.queryForObject("SELECT count(*) FROM upgrade_test.inbox_events WHERE event_id=?",
                Integer.class, event)).isEqualTo(2);
        db.update("""
                INSERT INTO upgrade_test.incidents(id, source, source_event_id, service, environment,
                    severity, summary, question, window_start, window_end, occurred_at, payload_hash)
                VALUES (?, 'generic', ?, 'search', 'production', 'HIGH', 'Errors', 'Investigate',
                    now() - interval '1 minute', now(), now(), 'new')
                """, UUID.randomUUID(), event);
    }

    @Test
    void manualIdentityAndKeyReuseAreTransactional() {
        UUID id = UUID.randomUUID();
        Instant now = Instant.now();
        var request = new IncidentIntake.Request(id, "catalog", "local", "HIGH", "Lag increased",
                "Investigate lag", now.minusSeconds(60), now, null, "manual");
        var first = intake.manual(request, "operator", "first");
        assertThat(intake.manual(request, "operator", "first")).isEqualTo(first);
        assertThat(intake.manual(request, "operator", "second")).isEqualTo(first);
        assertThat(db.queryForObject("SELECT count(*) FROM investigations WHERE incident_id=?", Integer.class,
                first.incidentId())).isEqualTo(1);
        var changed = new IncidentIntake.Request(id, "catalog", "local", "HIGH", "Different input",
                "Investigate lag", now.minusSeconds(60), now, null, "manual");
        assertThatThrownBy(() -> intake.manual(changed, "operator", "first"))
                .isInstanceOf(org.springframework.web.server.ResponseStatusException.class);
    }

    @Test
    void kafkaRedeliveryCreatesOneInvestigationAndConflictingContentIsRejected() throws Exception {
        UUID id = UUID.randomUUID();
        Instant now = Instant.now();
        String payload = intake.encode(Map.of("eventId", id, "eventType", "AlertRaised", "schemaVersion", 1,
                "occurredAt", now, "correlationId", id, "source", "test-monitor",
                "payload", Map.of("service", "catalog", "environment", "local", "severity", "HIGH",
                        "summary", "Lag grew", "windowStart", now.minusSeconds(60), "windowEnd", now)));
        kafka.send("ops.alerts.v1", "catalog/local", payload).get(10, TimeUnit.SECONDS);
        kafka.send("ops.alerts.v1", "catalog/local", payload).get(10, TimeUnit.SECONDS);
        kafka.send("ops.alerts.v1", "catalog/local", payload.replace("Lag grew", "Different event"))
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
        String source = "catalog-reindex";
        var old = new KnowledgeStore.Input(source, "Catalog runbook", "RUNBOOK", "# Catalog\nold_lookup_marker","catalog","local");
        UUID first = knowledge.enqueue(old);
        assertThat(knowledge.enqueue(old)).isEqualTo(first);
        await().atMost(Duration.ofSeconds(15)).untilAsserted(() ->
                assertThat(knowledge.job(first)).containsEntry("state", "COMPLETE"));
        var published = knowledge.job(first);
        UUID doc = (UUID) published.get("document_id");
        UUID oldVersion = (UUID) published.get("version_id");
        var updated = new KnowledgeStore.Input(source, "Catalog runbook", "RUNBOOK", "# Catalog\nnew_lookup_marker","catalog","local");
        UUID next = knowledge.enqueue(updated);
        await().atMost(Duration.ofSeconds(15)).untilAsserted(() ->
                assertThat(knowledge.job(next)).containsEntry("state", "COMPLETE"));
        UUID newVersion = (UUID) knowledge.job(next).get("version_id");
        assertThat(newVersion).isNotEqualTo(oldVersion);
        assertThat(knowledge.version(doc, oldVersion)).containsEntry("content", old.content());
        String prose = "why new_lookup_marker missingterm";
        assertThat(knowledge.search(prose, KnowledgeStore.Strategy.STRICT_HYBRID,"catalog","local"))
                .allSatisfy(hit -> assertThat(hit.lexicalRank()).isNull());
        assertThat(knowledge.search(prose, KnowledgeStore.Strategy.HYBRID,"catalog","local"))
                .anySatisfy(hit -> assertThat(hit.lexicalRank()).isEqualTo(1));
        assertThat(knowledge.search("new_lookup_marker",false,"notifications","staging")).isEmpty();
        assertThat(knowledge.search("new_lookup_marker",false,"catalog","local")).isNotEmpty()
                .allSatisfy(hit -> assertThat(hit.versionId()).isEqualTo(newVersion));
    }

    @Test void unknownScopesFailAndEventIdentityIsPerSource() {
        Instant now=Instant.now();
        var id=UUID.randomUUID();
        var bad=new IncidentIntake.Request(id,"catalog","prod","HIGH","Errors","Investigate",now.minusSeconds(60),now,null,null);
        assertThatThrownBy(()->intake.alert(bad,"generic",now,"a"))
            .isInstanceOf(org.springframework.web.server.ResponseStatusException.class);
        var good=new IncidentIntake.Request(id,"catalog","local","HIGH","Errors","Investigate",now.minusSeconds(60),now,null,null);
        var first=intake.alert(good,"generic",now,"a");
        assertThat(intake.alert(good,"generic",now,"a")).isEqualTo(first);
        assertThat(intake.alert(good,"grafana",now,"b")).isNotEqualTo(first);
        assertThatThrownBy(()->intake.alert(good,"generic",now,"changed"))
            .isInstanceOf(org.springframework.web.server.ResponseStatusException.class);
    }
}
