# Architecture

Two independently built applications communicate over Kafka and MCP. Each has a separate PostgreSQL database. Incident Context Gateway owns all provider adapters, webhook credentials and private routing. AI Incident Copilot owns investigation state, model calls, retrieval, captured evidence and reports.

1. The gateway authenticates a webhook, normalizes its time and severity and resolves the service scope. One transaction records a redacted alert in an outbox. A 202 response confirms durable acceptance and returns an event ID.
2. The relay leases due events, commits the lease and publishes to ops.alerts.v1. Failed or interrupted deliveries can repeat. The Copilot deduplicates by source and event ID and rejects conflicting payloads. Operators can also start an investigation from the console.
3. At startup the Copilot retrieves public scopes through authenticated GET /api/v1/scopes. A binding identifies the gateway mapping. Stale gateway events are rejected to the dead-letter path. Stored investigations with an obsolete mapping must be resubmitted. Existing completed reports remain readable.
4. AgentWorker claims work with SKIP LOCKED and refreshes a fenced lease. It attaches the stored scope and window to read-only MCP requests. The model supplies only tool-specific arguments. The gateway checks the scope and accesses a provider only on demand. Scope discovery itself does not query providers.
5. The Copilot validates scope, time window, schema version and citations before presenting evidence. Reviewed runbooks stay in the Copilot. Provider failures and unavailable evidence are visible in investigation steps. An engineer decides whether to act.

The registry is loaded at startup. Restart both applications after a mapping change. There is no automatic deployment discovery. Use separate deployments for distinct trust boundaries. The gateway checks the scope and maximum window for a trusted service client. Its bearer token is not restricted to one incident.

See [contracts](API.md), [tool boundaries](MCP.md), [workflow](WORKFLOW_AND_RECOVERY.md) and [design trade-offs](SYSTEM_DESIGN.md).
