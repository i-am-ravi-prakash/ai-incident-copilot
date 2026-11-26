package com.ravi.incidentcopilot.copilot.remediation;

import jakarta.validation.Valid;
import java.net.URI;
import java.security.Principal;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
class RecoveryEndpoints {
    private final RecoveryService recovery;

    RecoveryEndpoints(RecoveryService recovery) {
        this.recovery = recovery;
    }

    @GetMapping("/actions/{id}")
    Map<String, Object> action(@PathVariable UUID id) {
        return recovery.detail(id);
    }

    @PostMapping("/actions/{id}/approve")
    Map<String, UUID> approve(@PathVariable UUID id, @Valid @RequestBody RecoveryService.Decision decision,
            @RequestHeader("Idempotency-Key") String key, Principal actor) {
        return Map.of("proposalId", recovery.decide(id, decision, actor.getName(), key, true));
    }

    @PostMapping("/actions/{id}/reject")
    Map<String, UUID> reject(@PathVariable UUID id, @Valid @RequestBody RecoveryService.Decision decision,
            @RequestHeader("Idempotency-Key") String key, Principal actor) {
        return Map.of("proposalId", recovery.decide(id, decision, actor.getName(), key, false));
    }

    @PostMapping("/actions/{id}/execute")
    ResponseEntity<Map<String, UUID>> execute(@PathVariable UUID id, @Valid @RequestBody RecoveryService.Execute body,
            @RequestHeader("Idempotency-Key") String key, Principal actor) {
        var operation = recovery.queue(id, body, actor.getName(), key);
        return ResponseEntity.accepted().location(URI.create("/api/v1/action-executions/" + operation))
                .body(Map.of("operationId", operation));
    }

    @GetMapping("/action-executions/{id}")
    Map<String, Object> execution(@PathVariable UUID id) {
        return recovery.execution(id);
    }
}
