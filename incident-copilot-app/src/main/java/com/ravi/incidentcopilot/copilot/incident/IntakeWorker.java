package com.ravi.incidentcopilot.copilot.incident;

import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
class IntakeWorker {
    private final JdbcTemplate db;
    private final UUID owner = UUID.randomUUID();

    IntakeWorker(JdbcTemplate db) {
        this.db = db;
    }

    @Scheduled(fixedDelayString = "${intake.worker.delay-ms:1000}")
    void runSmokeTask() {
        var claims = db.query("""
                WITH claim AS (
                    SELECT id FROM investigations
                    WHERE execution_mode='NO_MODEL_SMOKE'
                    AND (state = 'QUEUED' OR (state = 'RUNNING' AND lease_expires_at < now()))
                    ORDER BY created_at FOR UPDATE SKIP LOCKED LIMIT 1
                )
                UPDATE investigations i SET state = 'RUNNING', fence = i.fence + 1, lease_owner = ?,
                    lease_expires_at = now() + interval '30 seconds', updated_at = now()
                FROM claim WHERE i.id = claim.id RETURNING i.id, i.fence
                """, (rs, row) -> new Claim(rs.getObject("id", UUID.class), rs.getLong("fence")), owner);

        for (Claim claim : claims) {
            db.update("""
                    UPDATE investigations SET state = 'ANALYSIS_COMPLETE', updated_at = now(),
                        checkpoint = '{"task":"intake-smoke","modelCalls":0}'::jsonb,
                        lease_owner = NULL, lease_expires_at = NULL
                    WHERE id = ? AND lease_owner = ? AND fence = ? AND lease_expires_at > now()
                    """, claim.id(), owner, claim.fence());
        }
    }

    private record Claim(UUID id, long fence) {}
}
