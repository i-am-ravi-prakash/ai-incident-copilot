package com.ravi.incidentcopilot.copilot.incident;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ravi.incidentcopilot.copilot.agent.AgentModels;
import com.ravi.incidentcopilot.copilot.remediation.RecoveryService;
import java.security.Principal;
import java.util.UUID;
import java.time.Instant;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@Controller
class IncidentBrowser {
    private final IncidentIntake intake;

    private final RecoveryService recovery;
    private final JdbcTemplate db;
    private final ObjectMapper json;
    private final AgentModels models;
    private final DemoControl demo;

    IncidentBrowser(IncidentIntake intake, RecoveryService recovery, JdbcTemplate db, ObjectMapper json,
                    AgentModels models, DemoControl demo) {
        this.intake = intake;
        this.recovery = recovery;
        this.db = db;
        this.json = json;
        this.models = models;
        this.demo = demo;
    }

    @GetMapping({"/", "/ui/incidents"})
    String list(Model model, jakarta.servlet.http.HttpServletRequest request,
                @RequestParam(defaultValue = "") String severity, @RequestParam(defaultValue = "") String state) {
        model.addAttribute("incidents", intake.list(0, 50, severity.isBlank() ? null : severity, state.isBlank() ? null : state));
        model.addAttribute("severity", severity);
        model.addAttribute("selectedState", state);
        model.addAttribute("states", java.util.List.of("QUEUED", "RUNNING", "ANALYSIS_COMPLETE", "WAITING_APPROVAL",
                "READY_TO_EXECUTE", "RECOVERING", "VERIFYING", "RESOLVED", "ESCALATED", "FAILED", "CANCELLED"));
        model.addAttribute("formKey", UUID.randomUUID());
        model.addAttribute("mode", models.mode());
        model.addAttribute("operator", request.isUserInRole("OPERATOR"));
        return "incidents";
    }

    @GetMapping("/ui/observability")
    String observability(Model model) {
        String mode = models.mode();
        model.addAttribute("mode", mode);
        model.addAttribute("states", db.queryForList("""
                SELECT state, count(*) AS total FROM investigations
                WHERE execution_mode=? AND created_at >= now()-interval '24 hours'
                GROUP BY state ORDER BY total DESC, state
                """, mode));
        model.addAttribute("steps", db.queryForList("""
                SELECT s.kind,s.name,count(*) AS total,
                       count(*) FILTER (WHERE s.status='FAILED') AS failures,
                       count(*) FILTER (WHERE s.status='REUSED') AS reused,
                       percentile_disc(0.95) WITHIN GROUP (ORDER BY s.duration_ms)
                           FILTER (WHERE s.status='COMPLETE') AS p95
                FROM investigation_steps s JOIN investigations i ON i.id=s.investigation_id
                WHERE i.execution_mode=? AND s.created_at >= now()-interval '24 hours'
                GROUP BY s.kind,s.name ORDER BY failures DESC,total DESC,s.name LIMIT 30
                """, mode));
        model.addAttribute("recent", db.queryForList("""
                SELECT id,incident_id,state,model_turns,tool_calls,error_code FROM investigations
                WHERE execution_mode=? AND created_at >= now()-interval '24 hours'
                ORDER BY created_at DESC LIMIT 10
                """, mode));
        return "observability";
    }

    @GetMapping("/ui/incidents/{id}")
    @SuppressWarnings("unchecked")
    String detail(@PathVariable UUID id, Model model, jakarta.servlet.http.HttpServletRequest request) throws java.io.IOException {
        var incident = intake.detail(id);
        boolean pending = false;
        for (var run : (java.util.List<java.util.Map<String, Object>>) incident.get("investigations")) {
            pending |= java.util.Set.of("QUEUED", "RUNNING", "RECOVERING", "VERIFYING").contains(run.get("state"));
            run.put("report", null);
            if (run.get("report_body") instanceof String body) {
                run.put("report", json.readValue(body, java.util.Map.class));
            }
            run.put("evidence", db.queryForList("""
                    SELECT id,source,captured_at,excerpt::text FROM evidence_items
                    WHERE investigation_id=? ORDER BY captured_at LIMIT 20
                    """, run.get("id")));
        }
        model.addAttribute("incident", incident);
        model.addAttribute("pending", pending);
        model.addAttribute("operator", request.isUserInRole("OPERATOR"));
        return "incident";
    }

    @PostMapping("/ui/demo/scenario")
    String scenario(@RequestParam String name) {
        demo.set(new DemoControl.Scenario(name));
        return "redirect:/ui/incidents";
    }

    @PostMapping("/ui/incidents")
    String create(@RequestParam UUID key, @RequestParam String question, Principal principal) {
        if (question.isBlank() || question.length() > 500) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.BAD_REQUEST, "Invalid question");
        }
        // Reuse the original time window when the browser retries a submitted form.
        var times = db.queryForList("""
                SELECT i.window_end FROM idempotency_records k JOIN incidents i ON i.id=k.incident_id
                WHERE k.principal=? AND k.endpoint='incident-create' AND k.key=?
                """, principal.getName(), key.toString());
        Instant end = times.isEmpty() ? Instant.now().truncatedTo(java.time.temporal.ChronoUnit.MICROS)
                : ((java.sql.Timestamp) times.getFirst().get("window_end")).toInstant();
        var request = new IncidentIntake.Request(key, "payment-service", "local", "HIGH",
                question, question, end.minusSeconds(300), end, null, "manual");
        return "redirect:/ui/incidents/" + intake.manual(request, principal.getName(), key.toString()).incidentId();
    }

    @PostMapping("/ui/incidents/{incident}/actions/{proposal}/{command}")
    String action(@PathVariable UUID incident, @PathVariable UUID proposal, @PathVariable String command,
                  @RequestParam int version, @RequestParam(defaultValue = "Reviewed in local console") String reason,
                  Principal principal) {
        var proposed = recovery.detail(proposal);
        boolean belongs = Boolean.TRUE.equals(db.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM investigations WHERE id=? AND incident_id=?)",
                Boolean.class, proposed.get("investigation_id"), incident));
        if (!belongs || reason.isBlank() || reason.length() > 500) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.BAD_REQUEST, "Invalid proposal or reason");
        }
        String key = proposal + "-" + version;
        switch (command) {
            case "approve" -> recovery.decide(proposal, new RecoveryService.Decision(version, reason),
                    principal.getName(), key, true);
            case "reject" -> recovery.decide(proposal, new RecoveryService.Decision(version, reason),
                    principal.getName(), key, false);
            case "execute" -> recovery.queue(proposal, new RecoveryService.Execute(version), principal.getName(), key);
            default -> throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.NOT_FOUND);
        }
        return "redirect:/ui/incidents/" + incident;
    }
}
