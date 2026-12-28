# AI Incident Copilot

Investigate an alert using logs, source code at a pinned GitHub revision, and reviewed runbooks. The Copilot produces a report with citations, hypotheses, unknowns and suggested next steps. It has **read-only access** to monitored services. No recovery command, code change or deployment is available to the model.

**Java 21 · Spring Boot · Spring AI · MCP · Kafka · PostgreSQL · pgvector**

## Quick start

Use Java 21, Docker Compose v2, Bash, Python 3.9+, curl and OpenSSL. Start Docker Desktop, then run from the repository root.

```bash
./scripts/dev-up.sh --mode demo
./scripts/demo.sh
python3 scripts/check-console.py
```

Open [the incident console](http://127.0.0.1:8080/ui/incidents) or use the address printed by the launcher. Sign in as `operator` or `viewer` using the corresponding `UI_OPERATOR_PASSWORD` or `UI_VIEWER_PASSWORD` from the generated private `.env`. The demo script indexes four documents and submits manual, generic and Datadog catalog alerts plus a Grafana webhook for notifications. Select an investigation to inspect the captured source lines and logs. Use `./scripts/dev-down.sh` to stop this project without deleting its volumes.

The default registry serves **synthetic replay evidence** for two independent service scopes. Demo mode uses scripted checks and deterministic embeddings. Live mode uses a real model and embeddings. Switching models does not turn fixtures into provider data.

## Example investigation

A catalog lookup logs a null pointer exception at `Catalog.java:3`. The investigator searches for the file, captures the surrounding code, checks for recent changes and retrieves the catalog runbook. The source shows a call to `item.name()`. A missing item is a hypothesis. The suggested next step is to reproduce the lookup with a missing record and inspect the caller. There is no assertion that a deployment caused the exception or that it was fixed.

## Connect a service

Register a service and environment, configure its log provider and select an exact GitHub commit. No code or database changes to the monitored application are required. Follow [provider setup and webhook examples](docs/API.md). Use only sources you are authorized to inspect. A hosted model receives excerpts, so review the [security boundaries](docs/SECURITY.md) first.

```mermaid
flowchart LR
    A[Grafana / Datadog / generic webhook] --> I[Incident intake]
    B[Manual API / UI / Kafka] --> I
    I --> D[(PostgreSQL)]
    D --> W[Leased investigation worker]
    W <--> L[Spring AI chat in live mode]
    W <--> M[Read-only MCP server]
    M --> G[GitHub at pinned SHA]
    M --> T[Loki or Datadog logs]
    W --> K[Scoped hybrid retrieval]
    K --> D
    W --> V[Citation validation]
    V --> R[Report and evidence console]
```

## Local validation

```bash
./mvnw verify
python3 scripts/validate-evaluation.py
./scripts/evaluate.sh --mode demo --max-cases 40
```

On Apple Silicon, stop the demo first, then use `./scripts/mac-live.sh` for native Ollama and `./scripts/mac-stop.sh` to stop. This may download models. See [setup](docs/development/SETUP.md), [agent](docs/AGENT.md), [MCP](docs/MCP.md), [retrieval](docs/RAG.md), [architecture](docs/ARCHITECTURE.md), [interview guide](docs/SYSTEM_DESIGN.md), [evaluation](docs/EVALUATION.md), [observability](docs/OBSERVABILITY.md) and [validation log](docs/development/PROJECT_PROGRESS.md).

### Upgrading an existing installation

Stop old workers first. Flyway V8 preserves completed reports and historical records, and marks legacy in-flight work escalated for manual review. Old incidents have no trustworthy repository mapping. Re-submit them against a registered scope. The old simulator container, if present, is outside the new Compose definition. Stop it separately. Keep existing volumes and database credentials. The original brief and v1 replay data are historical records only.
