# AI Incident Copilot

AI Incident Copilot helps an operator investigate failures in a simulated payment system. It collects logs and metrics through the Model Context Protocol (MCP), retrieves runbooks and historical incidents, and produces a report with evidence for each observation.

A model can recommend a recovery action. Application rules check the evidence, an operator approves a specific proposal, and a separate worker applies the change to the simulator. The incident stays open until fresh payment measurements confirm recovery.

**Java 21 · Spring Boot · Spring AI · Apache Kafka · PostgreSQL · pgvector · Docker Compose**

**Validation status** — The local demo uses scripted reasoning and deterministic vectors. Live Ollama and OpenAI chat adapters are implemented. Local Ollama embeddings were tested on 40 frozen retrieval questions. A [native M1 live investigation](docs/EVALUATION.md#native-mac-validation) passed the smoke check. Chat quality remains unmeasured.

[Run the demo](#quick-start) · [Follow an incident](#example-investigation) · [Inspect the evaluation](#evaluation-results) · [Browse the API](docs/API.md)

## Architecture

```mermaid
flowchart LR
    S[Payment simulator] -->|Alerts| K[Kafka]
    K --> I[Incident intake]
    I --> W[Investigation worker]
    W <-->|Live mode| L[Spring AI chat model]
    W -->|Read only| M[Operations MCP server]
    M -->|Telemetry| S
    W <--> D[(PostgreSQL + pgvector)]
    W --> P{Evidence supports action?}
    P -->|No| E[Analysis or escalation]
    P -->|Yes| A[Operator review]
    A -->|Approve then execute| R[Recovery worker]
    R -->|Predefined action| S
    R -->|Verify fresh metrics| M
```

The simulator owns payment state and the operation ledger. The copilot owns investigations, evidence and approvals. [Architecture and data ownership](docs/ARCHITECTURE.md) · [Failure handling and scaling](docs/SYSTEM_DESIGN.md)

## Demo walkthrough

![Illustrated pool incident showing the evidence, approval and verification stages](docs/assets/pool-investigation.svg)

This diagram illustrates the workflow. To inspect the actual report, run the [quick start](#quick-start), open the latest incident and follow its evidence IDs to the captured telemetry. The scenario script acts as the local operator and sends separate approval and execution requests.

## Example investigation

**Why are payments backing up?** Consumer lag shows that processing is falling behind. It cannot distinguish a database bottleneck from a slow gateway. The `db-pool` scenario uses the following evidence to narrow the diagnosis.

| Stage | What to inspect |
| --- | --- |
| Symptom | Logs contain `DB_CONNECTION_ACQUIRE_TIMEOUT`. |
| Corroboration | Active database connections equal pool capacity and the window includes acquisition timeouts. |
| Recent change | The simulator configuration shows two held connections. The deployment revision identifies the settings under review. |
| Context | Search the runbooks for connection acquisition and pool exhaustion. Check current metrics before relying on a runbook. |
| Decision | If the policy agrees, propose `RESTORE_DB_POOL` for the observed revision. Approval and execution are separate steps. |
| Verification | Look for new payment completions, zero new targeted timeouts and lower lag if a backlog existed. |

Compare this with `poison-message`. An invalid payment event needs investigation. Restoring pool settings would leave the bad event unexplained, so the demo escalates it.

## Key engineering features

- **Duplicate delivery** — Intake records the event identity, incident, investigation and outbox entry in one transaction.
- **Worker restarts** — Leases let another worker reclaim abandoned work. Fencing prevents the previous owner from committing a late result.
- **Ambiguous timeouts** — The recovery worker queries the simulator with the original operation ID when an execution response is lost.

## Technology stack

| Module | Responsibility |
| --- | --- |
| [incident-contracts](incident-contracts/) | Shared Java event and operation contracts |
| [payment-simulator](payment-simulator/) | Kafka payment workload, synthetic faults and recovery ledger |
| [ops-mcp-server](ops-mcp-server/) | Read-only telemetry over MCP Streamable HTTP |
| [incident-copilot-app](incident-copilot-app/) | Spring Boot UI and API, Spring AI, retrieval, approvals and recovery |

See [versions and configuration](docs/TECH_STACK.md) for the dependency and image choices.

## Quick start

Install Java 21, Docker with Compose, Python 3 and OpenSSL. Start Docker and run these commands from the repository root. Demo mode requires no model credentials.

```bash
./scripts/dev-up.sh --mode demo
python3 scripts/seed-knowledge.py
./scripts/smoke.sh --mode demo
./scripts/demo.sh --scenario db-pool
```

Open the [incident console](http://127.0.0.1:8080/ui/incidents) on the default port. Sign in as `operator` or `viewer` using the corresponding generated password in the local `.env`. Keep that file private.

Try the other scenarios one at a time.

```bash
./scripts/demo.sh --scenario downstream-timeout
./scripts/demo.sh --scenario poison-message
```

Stop with `./scripts/dev-down.sh` to preserve local data. See [demo troubleshooting and port overrides](docs/DEMO.md).

## Live on an 8 GB Apple Silicon Mac

Start Docker Desktop, install Java 21 and Python 3, then run this from the checkout root.

```bash
./scripts/mac-live.sh
```

This switches the current Compose project to live mode. It preserves volumes, runs Qwen 2.5 1.5B and Nomic embeddings on native Ollama, seeds the 21 documents and submits a real investigation. It requires no hosted API key. If the CLI is missing, the script downloads and verifies the pinned macOS binary under `.local/`. Allow about 1.3 GB for the two models on first use.

Look for `Local smoke checks passed.` and the printed investigation ID. Open the [incident console](http://127.0.0.1:8080/ui/incidents) and inspect the matching report and tool evidence. Use `./scripts/mac-stop.sh` to stop the stack and the native process started by the launcher. See [Mac setup and troubleshooting](docs/development/SETUP.md#apple-silicon-with-8-gb).

## Demo vs. live mode

| Component | Demo | Live |
| --- | --- | --- |
| Investigator | Scripted rules | Spring AI with Ollama or OpenAI chat |
| Embeddings | Deterministic word hashing | Ollama, 768 dimensions |
| Workload | Local synthetic payments | Local synthetic payments |
| Telemetry | Local MCP server | Local MCP server |

For manual live configuration, start Ollama and run `./scripts/prepare-models.sh`. Follow the [model configuration instructions](docs/development/SETUP.md#live-configuration) for the embedding digest, URL and chat provider. Even hosted chat uses local Ollama embeddings. Seed the live collection separately.

## Agent and MCP tools

The [agent](docs/AGENT.md) can request logs, database metrics, downstream metrics, consumer lag, recent deployments and dead-letter records from the [MCP server](docs/MCP.md). The application supplies the service, environment and time window. It validates tool arguments, records evidence and limits each investigation to eight model turns and twelve tool calls by default.

## Retrieval-augmented generation

The local `search_knowledge` tool searches 12 runbooks, eight synthetic incident histories and one topology document after seeding. PostgreSQL returns up to 20 cosine and 20 full-text candidates. Reciprocal rank fusion combines their rankings, then overlap filtering and a two-chunk limit per document leave up to six results. [Retrieval design and citation offsets](docs/RAG.md)

## Recovery and safety

The application validates evidence IDs and checks the proposed action against deterministic rules. Approval binds to a proposal version, parameter hash and expiry. Only the executor receives the simulator recovery credential. Verification requires at least three fresh samples over at least ten seconds. [Recovery state machine](docs/WORKFLOW_AND_RECOVERY.md) · [Security boundaries](docs/SECURITY.md)

## Evaluation results

On 40 frozen questions with one labeled source each, the revised hybrid search retrieved that source in the first six chunks for **21/40** questions, compared with **18/40** for strict hybrid search. Both used real Ollama embeddings. The questions guided development, so a separate holdout set is needed to estimate generalization. [Retrieval results and limitations](docs/EVALUATION.md#local-retrieval-comparison)

The [recorded local checks](docs/development/PROJECT_PROGRESS.md) cover different questions.

| Check | Recorded outcome | Scope |
| --- | --- | --- |
| Compose scenarios | Pool and gateway resolved, invalid event escalated | Local synthetic workload with scripted decisions |
| Frozen policy test | 40 cases passed | Scripted action and disposition checks without retrieval |
| Five-case replay | 5/5 action and disposition matches, 2/5 annotated sources retrieved by each strategy | Deterministic vectors and one label per query |

The replay shows that getting the expected action can coexist with poor retrieval. A matching action does not establish that a diagnosis is correct. See [evaluation methodology](docs/EVALUATION.md) for label handling, citation review and live comparisons.

## Observability

Open **Observability** from the incident console for 24-hour state counts, step failures, cache reuse, latency and links to recent investigations. For distributed traces, start the optional [OpenTelemetry and Jaeger demo](docs/OBSERVABILITY.md). Its checker looks for the copilot, MCP server and simulator in a single trace.

## Testing

```bash
python3 scripts/validate-evaluation.py
./mvnw verify
```

Full verification requires Docker for Testcontainers. Use `./mvnw verify -DskipITs` for the non-container suite. The MCP transport test opens a loopback socket. With the seeded demo running, use `./scripts/evaluate.sh --mode demo --max-cases 5` to reproduce the short replay.

## Design decisions and trade-offs

PostgreSQL keeps document versions, lexical search and vectors together. Exact search provides a baseline for this small corpus. A separate MCP process isolates telemetry credentials but adds a network dependency. If evidence is unavailable, the system can escalate. [More design decisions](docs/DECISIONS.md)

## Limitations and roadmap

The simulator supports two predefined recovery actions. Evidence IDs establish provenance, while factual support still needs review. Next steps include broader chat model comparisons and claim-level review. The [AWS deployment plan](infra/aws/README.md) describes future infrastructure.

## Additional documentation

- [API and authentication](docs/API.md)
- [IntelliJ and model setup](docs/development/SETUP.md)
- [Contributor guide](CONTRIBUTING.md)
- [Implementation history and traceability](docs/development/TRACEABILITY.md)
