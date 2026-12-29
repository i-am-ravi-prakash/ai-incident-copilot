# AI Incident Copilot

AI Incident Copilot helps on-call engineers trace an alert to the code involved, assess likely causes and decide what to check next.

It brings together logs, GitHub source code and lessons from past incidents in one report. Engineers can follow each citation back to the evidence and see which questions remain open.

The Incident Context Gateway pushes a short alert to the Copilot. The agent then asks for specific evidence as it investigates. The gateway handles differences between providers, so onboarding a service on an existing provider requires only configuration.

## How an investigation works

```mermaid
flowchart TD
    A["Grafana, Datadog or another alert source"] --> B["Incident Context Gateway"]
    B -->|Normalized alert via Kafka| C["Copilot investigation agent"]
    C -->|Read-only MCP requests| B
    B --> D["Logs, source code and optional database diagnostics"]
    D -->|Selected evidence via gateway| C
    C --> F["Find relevant runbooks and past incidents"]
    F --> G["Compare findings and validate citations"]
    G --> H["Report findings, possible causes and gaps"]
    H --> I["Engineer reviews the evidence and decides what to do"]
```

## Example investigation

In this sample incident, catalog lookups are failing. The Copilot follows a stack trace to the line where the request failed.

| Question | Finding |
| --- | --- |
| What failed? | The log records a `NullPointerException` at `Catalog.java:3` and identifies `item` as null. |
| Where did it happen? | The matching line calls `item.name()`. |
| What might explain it? | A lookup may have returned no matching record. The log alone cannot establish why `item` was null. |
| What should the engineer check? | Reproduce the lookup with a missing record and inspect how the caller handles an empty result. |

## Engineering decisions

- **Keep investigations separate.** Each registered service and environment maps to its own log source, repository path and commit. Adding a service requires configuration, with no changes to its application code.
- **Give the agent limited access.** The model chooses which read-only tools to call. The application enforces the scope and limits the number of calls. The agent cannot edit code, restart services or deploy fixes.
- **Make uncertainty visible.** The Copilot checks that citations point to evidence collected during the investigation. If the evidence is insufficient, it escalates the incident for human review.

[Architecture](docs/ARCHITECTURE.md) · [Gateway integration](docs/GATEWAY.md) · [AI investigation workflow](docs/AGENT.md) · [Evidence retrieval](docs/RAG.md) · [System design trade-offs](docs/SYSTEM_DESIGN.md)
