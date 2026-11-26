package com.ravi.incidentcopilot.copilot.agent;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

final class ScriptedInvestigator {
    static final List<String> CHECKS = List.of("ops_search_logs", "ops_get_database_metrics",
            "ops_get_downstream_metrics", "ops_get_consumer_lag", "ops_get_recent_deployments",
            "ops_get_dead_letter_records");

    private ScriptedInvestigator() {}

    record Captured(UUID id, JsonNode data) {}

    static String query(Map<String, Captured> checks) {
        boolean pool = has(checks, "DB_CONNECTION_ACQUIRE_TIMEOUT");
        boolean gateway = has(checks, "GATEWAY_TIMEOUT");
        if (pool && !gateway) {
            return "connection acquisition pool";
        }
        if (gateway && !pool) {
            return "gateway timeout";
        }
        return has(checks, "INVALID_PAYMENT_EVENT") ? "poison messages dead letter" : "insufficient evidence";
    }

    static Report report(Map<String, Captured> checks) {
        var logs = checks.get("ops_search_logs");
        var pool = checks.get("ops_get_database_metrics");
        var gateway = checks.get("ops_get_downstream_metrics");
        var deployments = checks.get("ops_get_recent_deployments");
        var dlt = checks.get("ops_get_dead_letter_records");
        var knowledge = checks.get(AgentTools.KNOWLEDGE);
        var observations = new ArrayList<Report.Observation>();
        if (has(checks, "INVALID_PAYMENT_EVENT")) {
            observations.add(new Report.Observation("The consumer recorded an invalid payment event.", List.of(logs.id())));
        }
        if (dlt != null && dlt.data().path("values").isArray() && !dlt.data().path("values").isEmpty()) {
            observations.add(new Report.Observation("The measured window contains dead-lettered records.", List.of(dlt.id())));
        }
        boolean poolFailure = has(checks, "DB_CONNECTION_ACQUIRE_TIMEOUT");
        boolean gatewayFailure = has(checks, "GATEWAY_TIMEOUT");
        if (poolFailure) {
            observations.add(new Report.Observation("Payment database connection acquisition timed out.", List.of(logs.id())));
        }
        if (gatewayFailure) {
            observations.add(new Report.Observation("Payment attempts exceeded the local gateway deadline.", List.of(logs.id())));
        }
        boolean full = pool != null
                && pool.data().at("/values/window/acquisition_timeouts").asInt() > 0
                && pool.data().at("/values/pool/activeConnections").asInt(-1)
                        == pool.data().at("/values/pool/capacity").asInt(-2);
        boolean delayed = gateway != null && gateway.data().at("/values/timeouts").asInt() > 0;
        var latest = deployments == null ? null : deployments.data().path("values").path(0);
        boolean scopedChange = latest != null && latest.path("revision").isIntegralNumber();
        var references = knowledge != null && knowledge.data().isArray() && !knowledge.data().isEmpty()
                ? List.of(knowledge.id()) : List.<UUID>of();
        if (!has(checks, "INVALID_PAYMENT_EVENT") && scopedChange && poolFailure != gatewayFailure
                && ((poolFailure && full && latest.path("held_connections").asInt() == 2)
                    || (gatewayFailure && delayed && latest.path("gateway_delay_ms").asInt() > 200))) {
            String cause = poolFailure ? "The payment pool is exhausted." : "The gateway delay exceeds the client deadline.";
            var metrics = poolFailure ? pool : gateway;
            var ids = List.of(logs.id(), metrics.id(), deployments.id());
            return new Report(1, cause, observations,
                    List.of(new Report.Hypothesis(cause, Report.Support.SUPPORTED, ids, List.of(),
                            List.of("No measurements after a recovery operation are available."))),
                    references, List.of(new Report.Action(poolFailure ? Report.Recovery.RESTORE_DB_POOL :
                            Report.Recovery.RESTORE_GATEWAY, "payment-service",
                            "Restore the targeted healthy simulator setting and verify processing.", ids)),
                    List.of("The effect of restoring the setting remains to be measured."),
                    Report.Disposition.RECOVERY_PROPOSED);
        }
        return new Report(1, "The collected operational evidence does not support a recovery proposal.",
                observations, List.of(), references, List.of(), List.of("Review the observed errors and missing signals."),
                Report.Disposition.INSUFFICIENT_EVIDENCE);
    }

    private static boolean has(Map<String, Captured> checks, String code) {
        var logs = checks.get("ops_search_logs");
        if (logs != null && logs.data().path("values").isArray()) {
            for (var event : logs.data().path("values")) {
                if (code.equals(event.path("code").asText())) {
                    return true;
                }
            }
        }
        return false;
    }
}
