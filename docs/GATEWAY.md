# Gateway integration

Use the sibling incident-context-gateway checkout for all provider integration. The investigation engine communicates using three versioned contracts.

| Direction | Interface | Purpose |
| --- | --- | --- |
| Gateway to Copilot | Kafka ops.alerts.v1 | An alert identity, occurrence time, service, environment, severity, redacted summary, window and mapping binding |
| Copilot to gateway | GET /api/v1/scopes | Read service names, environments, revisions, deployment flags, diagnostics availability and bindings at startup |
| Copilot to gateway | Streamable HTTP MCP /mcp | Read bounded evidence using the incident snapshot and the tool-specific parameters |

The shared launcher passes service settings to the gateway. For separate deployments, use the same broker, point OPS_MCP_URL at the gateway origin, set the same OPS_MCP_TOKEN and grant the consumer access to the alert topic. The Copilot does not require GitHub, Loki, Datadog or diagnostic credentials. Scope discovery requires a reachable gateway at startup. The gateway can buffer alerts independently when the Copilot is stopped.

## Follow one event

1. Send a webhook to the **gateway** using the [provider contract](API.md). A successful response contains an array of event IDs. A resolved Grafana alert contributes no ID.
2. Use the viewer API token to poll GET /api/v1/events/{eventId} on the **Copilot**. A 404 can mean processing is pending. A persistent 404 warrants checking the gateway outbox, broker offsets, mapping versions and ops.alerts.dlt.v1.
3. Use the returned investigationId with GET /api/v1/investigations/{id}/steps, /evidence and /report. Check timestamps, scope and cited excerpts. A real model may escalate.
4. For onboarding, choose distinct registered service names per environment, set a verified source revision and configure credentials on the gateway. Restart both services to refresh the scope catalog. A new supported service needs no Java code. A new provider protocol requires a gateway adapter.

The model cannot select a host, run arbitrary SQL or execute an application command. MCP credentials grant access across registered services in a single trust boundary. The built-in registry and replay contain synthetic data. Configure upstream filtering, scoped credentials, retention policies, TLS and broker authentication before handling private operational data.

## Connect a local metrics network

For an existing Docker monitoring network, export TELEMETRY_NETWORK with its name and PROMETHEUS_URL with the internal Prometheus origin. Use `COMPOSE_FILE=compose.yaml:compose.mac.yaml:compose.telemetry.yaml ./scripts/dev-up.sh --mode demo` or run `./scripts/mac-live.sh` with the same two variables exported. Only the gateway joins the monitoring network. It accepts Grafana alerts at `http://incident-context-gateway:8081/api/v1/hooks/grafana` with the configured webhook bearer. Keep that token separate from the MCP token.

Enable metrics in the gateway registry for selected services. The local model receives a bounded metrics summary alongside log evidence when the tool budget allows. A metric spike supports triage but cannot by itself establish a cause. Inspect the report and evidence separately to see what was actually cited.
