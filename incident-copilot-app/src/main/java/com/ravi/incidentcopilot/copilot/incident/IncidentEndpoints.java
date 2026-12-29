package com.ravi.incidentcopilot.copilot.incident;

import jakarta.validation.Valid;
import com.ravi.incidentcopilot.copilot.agent.AgentModels;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.net.URI;
import java.security.Principal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
class IncidentEndpoints {
    private final IncidentIntake intake;

    private final AgentModels models;

    IncidentEndpoints(IncidentIntake intake, AgentModels models) {
        this.intake = intake;
        this.models = models;
    }

    @GetMapping("/status")
    Map<String, Object> status() {
        return Map.of("executionMode", models.mode(), "modelCalls", "live".equals(models.mode()),
                "modelConfigs", models.allowed());
    }

    @PostMapping("/incidents")
    ResponseEntity<IncidentIntake.Accepted> create(@Valid @RequestBody IncidentIntake.Request request,
            @RequestHeader("Idempotency-Key") String key, Principal principal) {
        var accepted = intake.manual(request, principal.getName(), key);
        return ResponseEntity.accepted().location(URI.create("/api/v1/incidents/" + accepted.incidentId()))
                .body(accepted);
    }

    @PostMapping("/incidents/{id}/investigations")
    ResponseEntity<IncidentIntake.Accepted> followup(@PathVariable UUID id,
            @Valid @RequestBody IncidentIntake.Followup request,
            @RequestHeader("Idempotency-Key") String key, Principal principal) {
        var accepted = intake.followup(id, request, principal.getName(), key);
        return ResponseEntity.accepted().location(URI.create("/api/v1/investigations/" + accepted.investigationId()))
                .body(accepted);
    }

    @GetMapping("/incidents")
    List<Map<String, Object>> list(@RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(required = false) String severity, @RequestParam(required = false) String state) {
        return intake.list(page, size, severity, state);
    }

    @GetMapping("/events/{eventId}")
    IncidentIntake.Accepted byEvent(@PathVariable UUID eventId) {
        return intake.byEvent(eventId);
    }

    @GetMapping("/incidents/{id}")
    Map<String, Object> detail(@PathVariable UUID id) {
        return intake.detail(id);
    }
}
