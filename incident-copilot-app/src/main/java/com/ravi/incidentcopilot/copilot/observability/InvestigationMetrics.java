package com.ravi.incidentcopilot.copilot.observability;

import io.micrometer.core.instrument.MeterRegistry;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
class InvestigationMetrics {
    private final JdbcTemplate db;
    private final Map<String, AtomicLong> investigationStates = new ConcurrentHashMap<>();

    InvestigationMetrics(JdbcTemplate db, MeterRegistry registry) {
        this.db = db;
        for (String state : java.util.List.of("QUEUED", "RUNNING", "ANALYSIS_COMPLETE", "WAITING_APPROVAL",
                "READY_TO_EXECUTE", "RECOVERING", "VERIFYING", "RESOLVED", "ESCALATED", "FAILED", "CANCELLED")) {
            var gauge = new AtomicLong();
            investigationStates.put(state, gauge);
            io.micrometer.core.instrument.Gauge.builder("incident.investigations", gauge, AtomicLong::get)
                    .tag("state", state).register(registry);
        }
    }

    @Scheduled(fixedDelay = 5000)
    void refresh() {
        var counts = db.queryForList("SELECT state,count(*) AS count FROM investigations GROUP BY state");
        var snapshot = new java.util.HashMap<String, Long>();
        for (var row : counts) {
            snapshot.put(row.get("state").toString(), ((Number) row.get("count")).longValue());
        }
        investigationStates.forEach((state, gauge) -> gauge.set(snapshot.getOrDefault(state, 0L)));
    }
}
