package com.ravi.incidentcopilot.copilot.incident;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ravi.incidentcopilot.contracts.Redact;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Validator;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/hooks")
class AlertHooks {
    private final IncidentIntake intake;
    private final Validator validator;
    private final ObjectMapper json;

    AlertHooks(IncidentIntake intake, Validator validator, ObjectMapper json) {
        this.intake = intake;
        this.validator = validator;
        this.json = json;
    }

    @PostMapping(value="/{provider:grafana|datadog|generic}", consumes="application/json")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Transactional
    public List<IncidentIntake.Accepted> accept(@PathVariable String provider, HttpServletRequest http) throws IOException {
        byte[] body = http.getInputStream().readNBytes(65537);
        if (body.length > 65536) throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE);
        try {
            var root = json.reader().with(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                    .readTree(body);
            var results = new ArrayList<IncidentIntake.Accepted>();
            for (var request : normalize(provider,root)) {
                if (!validator.validate(request).isEmpty()) throw new IllegalArgumentException();
                results.add(intake.alert(request,provider,request.windowEnd(),intake.hash(request)));
            }
            return results;
        } catch (com.fasterxml.jackson.core.JsonProcessingException | IllegalArgumentException | java.time.DateTimeException invalid) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid alert payload");
        }
    }

    static List<IncidentIntake.Request> normalize(String provider, JsonNode root) {
        boolean grafana = provider.equals("grafana");
        JsonNode rows = grafana ? root.path("alerts") : new ObjectMapper().createArrayNode().add(root);
        if (!rows.isArray() || rows.isEmpty() || rows.size()>50) throw new IllegalArgumentException();
        var events = new ArrayList<IncidentIntake.Request>();
        for (var row : rows) {
            if ("resolved".equals(row.path("status").asText())) continue;
            if (grafana && !"firing".equals(row.path("status").asText())) throw new IllegalArgumentException();
            var tags = grafana ? row.path("labels") : row;
            String service = field(tags,"service");
            String env = field(tags,tags.has("environment") ? "environment" : "env");
            String summary = grafana ? row.at("/annotations/summary").asText(tags.path("alertname").asText())
                    : field(row,row.has("summary") ? "summary" : "title");
            String severity = switch (tags.path("severity").asText("medium").toLowerCase(Locale.ROOT)) {
                case "critical","p1" -> "CRITICAL";
                case "high","error","p2" -> "HIGH";
                case "warning","warn","medium","p3" -> "MEDIUM";
                case "info","low","p4","p5" -> "LOW";
                default -> throw new IllegalArgumentException();
            };
            String id = field(row,grafana ? "fingerprint" : "id");
            String time = field(row,grafana ? "startsAt" : "timestamp");
            Instant at = time.matches("[0-9]{13}") ? Instant.ofEpochMilli(Long.parseLong(time)) :
                time.matches("[0-9]{10}") ? Instant.ofEpochSecond(Long.parseLong(time)) : Instant.parse(time);
            String identity = provider + "|" + service + "|" + env + "|" + id + (grafana ? "|" + at : "");
            events.add(new IncidentIntake.Request(UUID.nameUUIDFromBytes(identity.getBytes(StandardCharsets.UTF_8)),
                service,env,severity,Redact.text(summary),"Investigate the alert and recommend next steps.",
                at.minusSeconds(900),at,null,null));
        }
        return events;
    }

    private static String field(JsonNode node, String name) {
        String value = node.path(name).asText("");
        if (value.isBlank() || value.length()>500) throw new IllegalArgumentException();
        return value;
    }
}
