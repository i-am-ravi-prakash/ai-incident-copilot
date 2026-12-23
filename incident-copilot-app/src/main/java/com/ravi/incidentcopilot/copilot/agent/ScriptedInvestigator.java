package com.ravi.incidentcopilot.copilot.agent;

import static com.ravi.incidentcopilot.copilot.agent.RecoveryPolicy.has;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

final class ScriptedInvestigator {
    static final List<String> CHECKS = List.of("ops_search_logs", "ops_get_database_metrics",
            "ops_get_downstream_metrics", "ops_get_consumer_lag", "ops_get_recent_deployments",
            "ops_get_dead_letter_records");

    private ScriptedInvestigator() {}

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
        var references = knowledge != null && knowledge.data().isArray() && !knowledge.data().isEmpty()
                ? List.of(knowledge.id()) : List.<UUID>of();
        var decision = RecoveryPolicy.evaluate(checks);
        if (decision.isPresent()) {
            String cause = poolFailure ? "The payment pool is exhausted." : "The gateway delay exceeds the client deadline.";
            var ids = decision.get().evidence();
            return new Report(1, cause, observations,
                    List.of(new Report.Hypothesis(cause, Report.Support.SUPPORTED, ids, List.of(),
                            List.of("No measurements after a recovery operation are available."))),
                    references, List.of(new Report.Action(decision.get().action(), "payment-service",
                            "Restore the targeted healthy simulator setting and verify processing.", ids)),
                    List.of("The effect of restoring the setting remains to be measured."),
                    Report.Disposition.RECOVERY_PROPOSED);
        }
        return new Report(1, "The collected operational evidence does not support a recovery proposal.",
                observations, List.of(), references, List.of(), List.of("Review the observed errors and missing signals."),
                Report.Disposition.INSUFFICIENT_EVIDENCE);
    }
}
