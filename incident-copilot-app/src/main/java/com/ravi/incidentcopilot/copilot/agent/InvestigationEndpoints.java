package com.ravi.incidentcopilot.copilot.agent;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/investigations/{id}")
class InvestigationEndpoints {
    private final JdbcTemplate db;
    private final ObjectMapper json;

    InvestigationEndpoints(JdbcTemplate db, ObjectMapper json) {
        this.db = db;
        this.json = json;
    }

    @GetMapping
    Map<String, Object> status(@PathVariable UUID id) {
        var rows = db.queryForList("""
                SELECT id,incident_id,state,model_config_id,execution_mode,provider,chat_model,prompt_version,
                prompt_hash,model_turns,tool_calls,error_code,created_at,updated_at
                ,(SELECT p.id FROM action_proposals p WHERE p.investigation_id=investigations.id) AS proposal_id
                FROM investigations WHERE id=?
                """, id);
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Investigation not found");
        }
        return rows.getFirst();
    }

    @GetMapping("/steps")
    List<Map<String, Object>> steps(@PathVariable UUID id) {
        status(id);
        return db.queryForList("""
                SELECT sequence,kind,status,name,payload::text,duration_ms,created_at
                FROM investigation_steps WHERE investigation_id=? ORDER BY sequence LIMIT 100
                """, id);
    }

    @GetMapping("/evidence")
    List<Map<String, Object>> evidence(@PathVariable UUID id) {
        status(id);
        return db.queryForList("""
                SELECT id,source,excerpt::text,content_hash,captured_at
                FROM evidence_items WHERE investigation_id=? ORDER BY captured_at LIMIT 100
                """, id);
    }

    @GetMapping("/report")
    JsonNode report(@PathVariable UUID id) throws IOException {
        var rows = db.queryForList("SELECT body::text FROM reports WHERE investigation_id=? ORDER BY version DESC LIMIT 1",
                String.class, id);
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Report not available");
        }
        return json.readTree(rows.getFirst());
    }

    @PostMapping("/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void cancel(@PathVariable UUID id) {
        int changed = db.update("""
                UPDATE investigations SET state='CANCELLED',updated_at=now(),lease_owner=NULL,lease_expires_at=NULL
                WHERE id=? AND state IN ('QUEUED','RUNNING','WAITING_APPROVAL','READY_TO_EXECUTE')
                """, id);
        if (changed == 0 && !"CANCELLED".equals(status(id).get("state"))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Investigation cannot be cancelled");
        }
    }
}
