package com.ravi.incidentcopilot.copilot.agent;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Pure eligibility rules shared by scripted reports and the live execution boundary. */
final class RecoveryPolicy {
    private RecoveryPolicy() {}

    record Decision(Report.Recovery action, long revision, List<UUID> evidence) {}

    static java.util.Optional<Decision> evaluate(Map<String, Captured> checks) {
        var logs = checks.get("ops_search_logs");
        var pool = checks.get("ops_get_database_metrics");
        var gateway = checks.get("ops_get_downstream_metrics");
        var deployments = checks.get("ops_get_recent_deployments");
        boolean poolFailure = has(checks, "DB_CONNECTION_ACQUIRE_TIMEOUT");
        boolean gatewayFailure = has(checks, "GATEWAY_TIMEOUT");
        boolean full = pool != null
                && pool.data().at("/values/pool/capacity").asInt() > 0
                && pool.data().at("/values/window/acquisition_timeouts").asInt() > 0
                && pool.data().at("/values/pool/activeConnections").asInt(-1)
                        == pool.data().at("/values/pool/capacity").asInt(-2);
        boolean delayed = gateway != null && gateway.data().at("/values/timeouts").asInt() > 0;
        var latest = deployments == null ? null : deployments.data().path("values").path(0);
        boolean scopedChange = latest != null && latest.path("revision").isIntegralNumber()
                && latest.path("revision").canConvertToLong();
        if (!has(checks, "INVALID_PAYMENT_EVENT") && scopedChange && poolFailure != gatewayFailure
                && ((poolFailure && full && latest.path("held_connections").asInt() == 2)
                    || (gatewayFailure && delayed && latest.path("gateway_delay_ms").asInt() > 200))) {
            var metrics = poolFailure ? pool : gateway;
            return java.util.Optional.of(new Decision(poolFailure ? Report.Recovery.RESTORE_DB_POOL :
                    Report.Recovery.RESTORE_GATEWAY, latest.get("revision").longValue(),
                    List.of(logs.id(), metrics.id(), deployments.id())));
        }
        return java.util.Optional.empty();
    }

    static boolean has(Map<String, Captured> checks, String code) {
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
