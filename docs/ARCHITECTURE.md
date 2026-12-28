# Architecture

Two Java processes share small contracts. The Copilot owns incident state, reports, retrieval, authentication, and model calls. The operations MCP server owns read-only log and source adapters. Each loads the same service registry. Neither connects to a monitored service's database.

1. Manual intake, authenticated webhooks, or Kafka supply service, environment and a bounded window. The registry selects repository, root, revision and provider. PostgreSQL stores a snapshot with the incident.
2. Intake commits an incident, queued run, deduplication key and lifecycle event atomically. The broker can redeliver. A conflicting event with the same identity is rejected. Outbox publication is at least once.
3. AgentWorker claims work with SKIP LOCKED, refreshes a fenced lease and reserves the model/tool budget before each operation. External I/O happens outside the claim transaction.
4. The model can select tools. The server fixes their scope and rejects arbitrary hosts, commands and unregistered targets. A changed registry snapshot escalates the run.
5. A validated JSON report links to immutable captured evidence. Engineers decide whether to act independently. There is no write tool or recovery worker.

See [workflow](WORKFLOW_AND_RECOVERY.md), [design trade-offs](SYSTEM_DESIGN.md) and [configuration](API.md).
