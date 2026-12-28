package com.ravi.incidentcopilot.copilot.incident;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class AlertHooksTest {
    private final ObjectMapper json = new ObjectMapper();
    @Test void groupedAlertsIgnoreResolvedAndKeepStableIdentity() throws Exception {
        var batch = json.readTree("""
            {"alerts":[{"status":"resolved"},{"status":"firing","labels":{"service":"catalog","env":"local",
            "severity":"P1","alertname":"Errors"},"fingerprint":"abc","startsAt":"2026-01-01T00:00:00Z"}]}
            """);
        var requests = AlertHooks.normalize("grafana",batch);
        assertThat(requests).hasSize(1).isEqualTo(AlertHooks.normalize("grafana",batch));
        assertThat(requests.getFirst().severity()).isEqualTo("CRITICAL");
    }
    @Test void datadogAcceptsEpochAndRedactsSecrets() throws Exception {
        var data = json.readTree("""
          {"service":"catalog","env":"local","id":"22","title":"failure token=secretvalue","timestamp":"1767225600000"}
          """);
        var request = AlertHooks.normalize("datadog",data).getFirst();
        assertThat(request.summary()).doesNotContain("secretvalue");
        assertThat(request.windowEnd().toString()).isEqualTo("2026-01-01T00:00:00Z");
        assertThatThrownBy(()->AlertHooks.normalize("generic",json.createObjectNode())).isInstanceOf(IllegalArgumentException.class);
    }
}
