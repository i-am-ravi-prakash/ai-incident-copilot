package com.ravi.incidentcopilot.copilot.remediation;

import static com.ravi.incidentcopilot.contracts.SimulatorContract.*;

import jakarta.persistence.EntityManager;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class RecoveryService {
    private final JdbcTemplate db;
    private final EntityManager auditStore;
    private final int ttl;

    RecoveryService(JdbcTemplate db, EntityManager auditStore, @Value("${APPROVAL_TTL_SECONDS:600}") int ttl) {
        this.db = db;
        this.auditStore = auditStore;
        this.ttl = Math.clamp(ttl, 1, 3600);
    }

    public record Decision(@Min(1) int version, @NotBlank @Size(max = 500) String reason) {}
    public record Execute(@Min(1) int version) {}

    public UUID recordProposal(UUID investigation, Action action, long revision, String reason) {
        UUID id = UUID.randomUUID();
        db.update("""
                INSERT INTO action_proposals (id,investigation_id,report_version,version,action_type,
                    expected_revision,parameter_hash,reason) VALUES (?,?,1,1,?,?,?,?)
                """, id, investigation, action.name(), revision, proposalHash(id, action.name(), revision), reason);
        return id;
    }

    public Map<String, Object> detail(UUID id) {
        var row = one("SELECT * FROM action_proposals WHERE id=?", id);
        row.put("approval", db.queryForList("SELECT * FROM approvals WHERE proposal_id=?", id));
        row.put("execution", db.queryForList("SELECT id,phase,failure_code FROM action_executions WHERE proposal_id=?", id));
        return row;
    }

    public Map<String, Object> execution(UUID id) {
        return one("""
                SELECT id,proposal_id,phase,baseline::text,observations::text,remote_result::text,failure_code,
                       started_at,verification_started_at,updated_at
                FROM action_executions WHERE id=?
                """, id);
    }

    @Transactional
    public UUID decide(UUID id, Decision decision, String principal, String key, boolean approved) {
        String command = approved ? "approve" : "reject";
        var proposal = lock(id, decision.version());
        String request = hash(id + "|" + decision.version() + "|" + decision.reason());
        UUID prior = prior(principal, command, key, request);
        if (prior != null) {
            return prior;
        }
        if (!"WAITING_APPROVAL".equals(proposal.get("state"))) {
            throw conflict("Proposal is not waiting for a decision");
        }
        db.update("""
                INSERT INTO approvals (proposal_id,proposal_version,parameter_hash,principal,decision,reason,expires_at)
                VALUES (?,?,?,?,?,?,now() + (? * interval '1 second'))
                """, id, decision.version(), proposal.get("parameter_hash"), principal,
                approved ? "APPROVED" : "REJECTED", decision.reason(), ttl);
        transition((UUID) proposal.get("investigation_id"), approved ? "READY_TO_EXECUTE" : "ANALYSIS_COMPLETE");
        remember(principal, command, key, request, id);
        audit(principal, command, id);
        return id;
    }

    @Transactional(noRollbackFor = ExpiredApproval.class)
    public UUID queue(UUID id, Execute request, String principal, String key) {
        var proposal = lock(id, request.version());
        String fingerprint = hash(id + "|" + request.version());
        UUID prior = prior(principal, "execute", key, fingerprint);
        if (prior != null) {
            return prior;
        }
        var existing = db.queryForList("SELECT id FROM action_executions WHERE proposal_id=?", UUID.class, id);
        if (!existing.isEmpty()) {
            remember(principal, "execute", key, fingerprint, existing.getFirst());
            return existing.getFirst();
        }
        if (!"READY_TO_EXECUTE".equals(proposal.get("state"))) {
            throw conflict("A valid approval is required");
        }
        UUID investigation = (UUID) proposal.get("investigation_id");
        boolean approved = Boolean.TRUE.equals(db.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM approvals WHERE proposal_id=? AND proposal_version=?
                AND parameter_hash=? AND decision='APPROVED' AND expires_at>now())
                """, Boolean.class, id, request.version(), proposal.get("parameter_hash")));
        if (!approved) {
            transition(investigation, "ESCALATED");
            throw new ExpiredApproval();
        }
        UUID operation = UUID.randomUUID();
        Action action = Action.valueOf(proposal.get("action_type").toString());
        long revision = ((Number) proposal.get("expected_revision")).longValue();
        String requestHash = operationHash(new Operation(operation, action, revision, null));
        db.update("""
                INSERT INTO action_executions (id,proposal_id,request_hash,phase) VALUES (?,?,?,'BASELINE')
                """, operation, id, requestHash);
        transition(investigation, "RECOVERING");
        remember(principal, "execute", key, fingerprint, operation);
        audit(principal, "execute", id);
        return operation;
    }

    private Map<String, Object> lock(UUID id, int version) {
        var row = one("""
                SELECT p.*, i.state FROM action_proposals p
                JOIN investigations i ON i.id=p.investigation_id WHERE p.id=? FOR UPDATE OF i
                """, id);
        long revision = ((Number) row.get("expected_revision")).longValue();
        if (version != (Integer) row.get("version")
                || !proposalHash(id, row.get("action_type").toString(), revision).equals(row.get("parameter_hash"))) {
            throw conflict("Proposal version or parameters changed");
        }
        return row;
    }

    private static String proposalHash(UUID id, String action, long revision) {
        return hash(id + "\n1\npayment-service\nlocal\n" + action + "\n" + revision);
    }

    private void audit(String principal, String command, UUID id) {
        auditStore.persist(new AuditEvent(principal, command, id, org.slf4j.MDC.get("traceId")));
    }

    private void transition(UUID investigation, String state) {
        db.update("UPDATE investigations SET state=?,updated_at=now() WHERE id=?", state, investigation);
    }

    private UUID prior(String principal, String command, String key, String hash) {
        if (key == null || !key.matches("[A-Za-z0-9._:-]{1,128}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid idempotency key");
        }
        // Transactional lock protects identities shared across different proposals.
        db.query("SELECT pg_advisory_xact_lock(hashtext(?))", result -> {},
                principal + "|" + command + "|" + key);
        var rows = db.queryForList("SELECT hash,result_id FROM action_requests WHERE principal=? AND operation=? AND key=?",
                principal, command, key);
        if (rows.isEmpty()) {
            return null;
        }
        var previous = rows.getFirst();
        if (!hash.equals(previous.get("hash"))) {
            throw conflict("Idempotency key reused with different request");
        }
        return (UUID) previous.get("result_id");
    }

    private void remember(String principal, String command, String key, String hash, UUID result) {
        db.update("INSERT INTO action_requests VALUES (?,?,?,?,?)", principal, command, key, hash, result);
    }

    private Map<String, Object> one(String query, UUID id) {
        var rows = db.queryForList(query, id);
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Recovery record not found");
        }
        return rows.getFirst();
    }

    private static ResponseStatusException conflict(String detail) {
        return new ResponseStatusException(HttpStatus.CONFLICT, detail);
    }

    private static final class ExpiredApproval extends ResponseStatusException {
        ExpiredApproval() {
            super(HttpStatus.CONFLICT, "Approval expired");
        }
    }
}
