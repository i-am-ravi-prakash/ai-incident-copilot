# AI Incident Copilot project specification

Investigate incidents for registered services. Give engineers a report that separates observations from hypotheses, links claims to captured evidence and identifies missing information. All actions against monitored systems are read-only.

## Requirements

1. Accept manual submissions and Kafka events. The separate Incident Context Gateway authenticates and normalizes provider webhooks. Validate scope and time window, deduplicate retries and reject conflicting payloads.
2. Snapshot the service, environment, revision and binding published by the gateway. Never let alert contents or model output change these boundaries.
3. Use bounded MCP tools to read logs, search paths, inspect source lines and review changes. Treat external content as untrusted. Keep provider credentials outside model inputs.
4. Retrieve reviewed documents by service, environment, active version and embedding collection. Keep evaluation labels separate from retrieved knowledge.
5. Persist work and evidence in PostgreSQL. Fence stale workers, limit model turns and tool calls, and keep provider calls outside database transactions.
6. Validate citations before publishing. Escalate insufficient evidence and show recommendations for human review. Expose reports and investigation steps through the authenticated API and console.

## Acceptance checks

- Follow the [setup guide](SETUP.md) and use Java 21 with the Maven Wrapper. Keep applied Flyway migrations immutable. Verify fresh installs and upgrades in isolated databases.
- Run the [demo](../DEMO.md) against the catalog and notifications examples. Check that evidence stays within the selected scope.
- Run the [evaluation suite](../EVALUATION.md). Distinguish scripted results, live model calls and live provider access in the [progress log](PROJECT_PROGRESS.md).
- See the [implementation map](TRACEABILITY.md) for test coverage and the [provider guide](../API.md) for configuration.
