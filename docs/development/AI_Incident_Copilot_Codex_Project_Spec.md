# AI Incident Investigation and Recovery Copilot

> Master implementation brief for Codex in IntelliJ IDEA.
> Prepared for Ravi Prakash on 24 November 2026.
> Project directory/repository name: `ai-incident-copilot`.
> Suggested Java package root: `com.ravi.incidentcopilot`.

## 0. How to use this file

Create or open the intended project directory in IntelliJ, place this file at its root, and open Codex with access to that directory. This document describes the target application; it is not a claim that the application has already been implemented or tested.

Codex is the coding assistant used to build the project. The finished application has its own chat/embedding configuration and its own MCP client/server. You do not need to turn IntelliJ itself into the application's MCP host to implement or run this design.

### Initial Codex prompt

```text
Read AI_Incident_Copilot_Codex_Project_Spec.md completely, along with any applicable
AGENTS.md instructions. Implement the project described in the specification.

Start by inspecting the repository and development environment. Then execute
Phase 0 and continue through the remaining phases in order. Write working code,
configuration, migrations, seed data, meaningful tests, scripts and documentation.
Do not stop after producing a plan or scaffolding. Make routine technical choices
yourself, record them, and run each phase's acceptance checks before advancing.

Preserve existing work. Keep PROJECT_PROGRESS.md current, including exact commands,
results, decisions, blockers and the next concrete step. If the session ends, leave
a clear checkpoint. Distinguish simulated demo behaviour from actual model calls.
Never invent passing checks, benchmark results or live-model validation.

Work locally. Create deployment instructions, but do not provision cloud resources,
publish the repository or deploy the application. If model credentials are absent,
complete independent work and document precisely which live checks remain blocked.
```

### Resume prompt

```text
Read AI_Incident_Copilot_Codex_Project_Spec.md, AGENTS.md if present, and
PROJECT_PROGRESS.md. Inspect the current code and git status. Continue from the
first incomplete acceptance criterion. Reuse completed implementation and passing
checks where still applicable. Update the checkpoint and explain what changed,
what was verified and what remains.
```

### Learning/review prompt

```text
Explain the implemented phase using the actual code paths and one end-to-end
request. Connect each AI concept to its implementation, explain the trade-offs,
and ask me five interview questions about this phase. Identify anything that is
simulated, unverified, or different from the specification.
```

Do not rely on this file being automatically loaded merely because it exists. Read it explicitly in the first prompt. During Phase 0, create a short root `AGENTS.md` that points to this brief and `PROJECT_PROGRESS.md`, without replacing unrelated existing instructions. The short instruction file should contain commands and project conventions, not a second copy of the specification.

## 1. Product goal and intended learning

Build a reproducible backend engineering portfolio project that helps an engineer investigate a failing payment-processing service. The system collects evidence, retrieves relevant knowledge, investigates through a bounded tool-calling agent, creates a cited report, and supports an explicitly approved recovery action in the demo environment.

The developer has approximately 7.2 years of Java, Spring Boot, microservices, Kafka and AWS experience. The project should teach applied AI engineering while demonstrating senior backend decisions: clear boundaries, transactional persistence, idempotency, asynchronous work, authorization, failure recovery, observability and measurable evaluation.

The application must answer these questions visibly:

1. What is failing, and what is the observed impact?
2. What evidence supports each possible explanation?
3. Which documents or previous incidents are relevant?
4. What remains unknown or contradictory?
5. What recovery action is proposed, and why?
6. Who approved that exact action?
7. Did the action execute, and did the measurements improve?

### Concrete demonstration

An engineer asks: "Payment processing has slowed down and Kafka consumer lag is increasing. Investigate what changed and suggest a recovery plan."

The application discovers database connection acquisition timeouts, an increase in active/pending connections, a recent configuration change and rising lag. It retrieves a connection-pool runbook, presents a supported hypothesis with evidence, and proposes restoring the demo service's healthy pool behaviour. An operator approves that stored proposal. The deterministic executor applies it once logically, handles retries, and checks actual processing progress and lag afterward.

The diagnosis must come from observable evidence. Never reveal a hidden scenario name, expected cause, benchmark answer, or simulator control flag to the model.

### AI learning coverage

| Topic | Required implementation |
| --- | --- |
| Model integration | Real Spring AI chat adapters, explicit model selection, timeouts and capability checks |
| Prompting | Versioned system instructions, evidence boundaries, output schemas and bounded context |
| Embeddings | A real embedding path, model/dimension metadata and controlled reindexing |
| Vector search | PostgreSQL/pgvector similarity queries with service/environment filtering |
| RAG | Ingestion, chunking, hybrid retrieval, citations and insufficient-evidence behaviour |
| Tool calling | Native model tool requests executed through an application-owned gateway |
| Agent | A bounded loop selecting investigative tools based on their previous results |
| Workflow | Persisted lifecycle, leases, checkpoints, cancellation, approval and resumption |
| MCP | A genuine SDK-based MCP server and a consuming MCP client |
| Multiple models | Configurable model registry and comparable evaluation runs |
| Memory | Explicit separation of run state, conversation history and reviewed historical knowledge |
| Reliability | Inbox/outbox, duplicate handling, bounded retries and idempotent recovery operations |
| Evaluation | Known-cause cases, retrieval scores, diagnosis checks, robustness and model comparisons |
| Operations | Structured logging, metrics, evidence provenance and honest cost reporting |

Fine-tuning, training a foundation model and multi-agent orchestration are outside the required scope. Document when they might become useful. One well-controlled agent is the required implementation.

## 2. Implementation contract for Codex

1. Implement executable software, not a document-only or hardcoded-response prototype.
2. Follow Phases 0–8 in Section 18. Complete the required core before optional extensions.
3. Inspect the existing repository before editing. If it already contains a compatible incident platform, extend it through these boundaries and document the mapping; do not generate a competing project inside it.
4. For an empty repository, use the structure and defaults in this brief.
5. Resolve routine implementation choices autonomously. Ask only for information that genuinely blocks dependent work, such as a required secret that is unavailable. Continue independent work while it is missing.
6. Do not install or reconfigure system-wide software automatically. Use the existing JDK, a project-local toolchain, Maven Wrapper and containers where practical. Report missing prerequisites precisely.
7. Preserve unrelated changes and data. Never run a destructive reset or delete Docker volumes as a routine fix.
8. Treat package versions, model capabilities and SDK methods as version-specific. Verify them against official documentation and the resolved dependencies. Do not paste APIs from incompatible tutorials.
9. Every required feature must have an implementation, appropriate verification and documentation. Mark incomplete criteria explicitly rather than silently dropping them.
10. No invented benchmark numbers, "production-grade" claims, fabricated screenshots, or statements that a live model was called when it was not.
11. Use concise code comments for non-obvious decisions. Explain concepts in the learning guide with links to actual classes.
12. Do not add additional agents, agent frameworks, services or cloud infrastructure merely to include more technology names.

### Continuity across Codex sessions

Maintain `PROJECT_PROGRESS.md` with:

- Current phase and checklist, including partially implemented criteria.
- Files/components completed and the relevant code entry points.
- Commands executed, execution date, exit status and a short result.
- Tests not run and their specific reasons.
- Dependency/model versions and architecture decisions.
- Current environment assumptions and known problems.
- The next concrete command or implementation step.

After a meaningful phase, provide a short summary: behaviour added, how it was checked, important limitations and the next step. Do not require approval between routine local implementation phases. Local commits are acceptable when repository policy allows them; remote pushes and external publication are outside this brief.

## 3. Stack and version selection

### Required choices

| Area | Choice |
| --- | --- |
| Language | Java 21 |
| Build | Maven with committed Maven Wrapper and one root reactor |
| Web/backend | Spring Boot, Spring MVC, validation, Spring Security and Actuator |
| AI | Spring AI for chat models, embeddings and MCP integration |
| Database | PostgreSQL with pgvector; Flyway owns schema changes |
| Persistence | JPA for transactional aggregates; JDBC for explicit hybrid retrieval and job claiming where clearer |
| Messaging | Spring for Apache Kafka; a local single-node KRaft broker |
| UI | Thymeleaf and small amounts of vanilla JavaScript/CSS |
| Local deployment | Docker Compose; optional native Ollama on macOS |
| Tests | JUnit, Mockito where useful, Testcontainers and bounded asynchronous assertions |
| API documentation | A compatible OpenAPI integration and checked request examples |
| Observability | Micrometer, structured JSON logs and correlation identifiers |
| CI | GitHub Actions workflow for build, meaningful tests and deterministic smoke checks |

Do not add Redis, MongoDB, a service registry, an API gateway or Kubernetes to the required core. PostgreSQL and Kafka are sufficient for the specified responsibilities.

### Version policy: perform this during Phase 0

1. Inspect the installed JDK, Maven, Docker and Compose versions, CPU architecture and ports.
2. Select a current **stable, mutually supported** Spring Boot and Spring AI release combination that supports Java 21. A known stable compatible combination is preferable to the newest incompatible releases.
3. Verify support using the versioned Spring AI getting-started page, release documentation, artifact availability and the actual resolved Maven dependency tree.
4. Import the Spring AI BOM. Use Boot dependency management for the related Spring/Jackson/Kafka stack. Avoid independent version overrides without a documented compatibility reason.
5. Pin Maven plugins, the wrapper distribution and container image versions. Avoid `latest`, snapshots, milestone repositories and unbounded dependency ranges.
6. Record the selected pair, image tags/digests, documentation links and verification date in `docs/TECH_STACK.md`.
7. Run a minimal compile plus an MCP connectivity smoke check early. Resolve API compatibility before building the larger application.

Do not interpret the documentation links at the end of this file as fixed versions. Their default release can change. Follow documentation for the release actually selected.

### Real model adapters

Implement these two chat-provider adapters through Spring AI:

- **Ollama:** a locally running, configurable chat model with verified native tool-calling capability.
- **OpenAI:** a configurable hosted chat model with verified tool-calling capability.

An Anthropic adapter is an optional extension. The application must support at least two named real model configurations; these can be two supported Ollama models if hosted credentials are unavailable.

Keep model identifiers in configuration. During implementation, verify and document a small local example that actually supports the required tool schema and final structured output. Do not assert that every model served by a provider supports tools. An unsupported model must fail its capability check clearly.

Use a separate embedding model configuration. The initial live path may use an Ollama embedding model such as a verified `nomic-embed-text` tag. Measure the returned vector dimension; do not infer it from a model name. Record the tag/digest, dimension and preprocessing/prefix rules from the model's documentation.

The Codex session's credentials are not application configuration. Do not copy IDE tokens into the project or assume a hosted application model is usable because Codex works. A hosted-model run uses that provider's application credentials. Provide a local-model route as well.

## 4. Architecture and repository layout

Use three independently runnable Java applications, plus a small shared contract module:

| Module | Responsibilities | Default port |
| --- | --- | --- |
| `incident-copilot-app` | Incident API/UI, knowledge ingestion/retrieval, model adapters, agent, workflow, approvals, executor and evaluation | 8080 |
| `ops-mcp-server` | Read-only operational MCP tools, resources and prompts; adapters over the simulator's narrow telemetry APIs | 8081 |
| `payment-simulator` | A real small Kafka payment consumer, switchable faults, measured telemetry, deployment history and predefined recovery operations | 8082 |
| `incident-contracts` | Small versioned event/API contracts shared across application boundaries | None |

The contract module must not contain JPA entities, Spring Boot applications, business services or cross-service repositories. Each application owns its persistence. A single local PostgreSQL instance may host separate databases/users for the copilot and simulator.

The copilot's deterministic executor calls the simulator's protected recovery API directly after approval. **Recovery operations are not model-callable MCP tools.** This keeps approval authority in application code while still teaching both MCP and normal service APIs.

```mermaid
flowchart TD
    U["Engineer UI or API"] --> C["Incident copilot"]
    C --> P["Copilot PostgreSQL and pgvector"]
    C --> L["Configured chat and embedding models"]
    C --> M["Read-only operations MCP server"]
    M --> S["Payment simulator telemetry"]
    C -->|"Approved recovery only"| S
    S --> K["Kafka: payment and alert topics"]
    K --> S
    K -->|"Alert ingestion"| C
```

Use a feature-oriented package structure inside the copilot:

```text
ai-incident-copilot/
  AI_Incident_Copilot_Codex_Project_Spec.md
  AGENTS.md
  PROJECT_PROGRESS.md
  README.md
  pom.xml
  mvnw
  mvnw.cmd
  .mvn/wrapper/
  .env.example
  .gitignore
  compose.yaml
  incident-contracts/
  incident-copilot-app/
    src/main/java/com/ravi/incidentcopilot/
      incident/
      knowledge/
      agent/
      model/
      tools/
      workflow/
      approval/
      remediation/
      evaluation/
      security/
      observability/
      config/
    src/main/resources/
      application*.yml
      db/migration/
      prompts/
      templates/
      static/
  ops-mcp-server/
  payment-simulator/
  knowledge/runbooks/
  knowledge/past-incidents/
  evaluation/cases/
  evaluation/ground-truth/
  evaluation/model-configs.example.json
  scripts/
  docs/
  infra/aws/
  .github/workflows/
```

`evaluation/ground-truth/` must never be ingested into the knowledge base or mounted into the live agent's tool-accessible data. Benchmark execution code may read it for scoring only.

## 5. Required user journeys

### A. Investigate an incoming alert

1. A simulator-generated Kafka alert or an authenticated API request creates an incident.
2. A short transaction stores the incident, a queued investigation and lifecycle outbox records.
3. A durable worker claims the investigation. No LLM call runs on a Kafka listener thread or inside a database transaction.
4. The agent gathers operational evidence through MCP and searches the knowledge base through a local retrieval tool.
5. The report lists observations, hypotheses, citations, unknowns and any recovery proposal.
6. The UI shows progress, completed tool calls, evidence and the report.

### B. Investigate a manual question

An operator creates an incident with a service, environment, time window and question. The same investigation path runs. A new question on an existing incident creates a new investigation with its own model/prompt version; it does not overwrite previous reports.

### C. Approve and execute recovery

An operator reviews a stored action proposal, its parameters and preconditions. Approval binds to that immutable proposal version. An explicit execute operation rechecks authorization, approval expiry and current simulator configuration revision, then invokes a predefined convergent recovery operation. Verification reads fresh measurements afterward.

### D. Insufficient evidence

If logs are missing, tools fail, sources contradict one another or the step budget is exhausted, the report explains the uncertainty. It may finish without a recovery proposal or enter `ESCALATED`. A generic plausible story is not a successful diagnosis.

### E. Resume after failure

Restarting the copilot must preserve investigations, completed steps, approvals and action operations. The worker resumes from durable state. It may repeat an interrupted read or model request; it must not create a second logical recovery operation.

### F. Compare models

An evaluation run submits the same held-out cases, corpus, retrieval configuration and tool evidence to selected named model configurations. Results display correctness, unsupported claims, latency, token usage and available cost estimates, including failed and incomplete runs.

## 6. Payment simulator: real behaviour with controlled faults

The simulator is a small test system, not a payment gateway. Use synthetic transaction identifiers and amounts; no real banking, customer or payment credentials are involved.

### Healthy path

- A bounded load generator publishes JSON payment requests to `payments.requested.v1`.
- Consumer group `payment-workers-v1` processes them and records a unique transaction result.
- A real PostgreSQL payment datasource and a small local gateway stub participate in processing.
- Idempotent transaction processing prevents duplicate records if a message is redelivered.
- Structured logs, timings, counters, datasource measurements and Kafka committed-offset lag are available through telemetry APIs.
- A separate control/telemetry datasource keeps fault-management endpoints responsive when the payment pool is exhausted.

### Required fault families

| Fault | Actual induced behaviour | Observable evidence | Recovery policy |
| --- | --- | --- | --- |
| Database pool exhaustion | Deliberately hold payment-pool connections until consumer operations experience bounded acquisition timeouts | Timeout log entries, active/pending pool measurements, reduced throughput and rising committed-offset lag | `RESTORE_DB_POOL` releases the held connections and restores the healthy desired state |
| Downstream timeout | The local gateway stub deliberately delays responses beyond the consumer client's timeout | Downstream duration/timeout logs, failed attempts and reduced processing rate | `RESTORE_GATEWAY` restores normal stub behaviour |
| Poison message | Publish an invalid or unsupported payment event and use bounded retries followed by a dead-letter topic | Validation/deserialization evidence, retry count, DLT record and offsets | Escalate for review; automatic replay is outside the required core |

For a poison message, lag may return to normal after dead-lettering. Do not require the agent to diagnose rising lag when it is not present. Expected output should reflect a DLT incident and the real observed impact.

### Simulator rules

1. Keep scenario control endpoints separate from telemetry endpoints.
2. MCP may call only telemetry endpoints. Never expose scenario toggles, answer labels, expected diagnoses or recovery credentials through MCP.
3. Logs must have stable IDs, UTC timestamps, service/environment, correlation/trace IDs, level and a structured message. Store a bounded, durable telemetry history in the simulator's control store so citations survive application restarts.
4. Fetch lag through Kafka AdminClient or equivalent actual committed/end offsets; include group, topic, partition, offsets and capture time. Document that committed-offset lag is not identical to instantaneous in-flight work.
5. Record configuration/deployment history when a relevant setting changes. The agent may see actual settings and change timestamps, but not the hidden test scenario identifier.
6. Label synthetic measurements and fixture-replay data clearly. Do not represent a JSON fixture as live Kafka or datasource telemetry.
7. Fault setup/recovery must not affect the copilot's database pool or the host machine.
8. Recovery uses desired healthy state and operation IDs; it must be convergent and safe to retry.
9. A normal restart reconstructs the simulator's desired control state. Test startup/reconciliation so a partially applied action is not silently reported as completed.
10. Bounded load, bounded retry counts, documented retention and cleanup prevent runaway local resource use.

## 7. Persistence, asynchronous work and Kafka

### Copilot data model

Design Flyway migrations for these logical records. Names may be adapted consistently, but responsibilities and constraints must remain.

| Record | Important fields and constraints |
| --- | --- |
| `incidents` | UUID, source, source event ID, service, environment, severity, question/summary, occurrence time, created time; unique source/event identity |
| `investigations` | Incident ID, state, model config, execution mode, prompt version, corpus/config snapshot, step counters, optimistic version, lease owner/expiry/fencing token, error and timestamps |
| `investigation_steps` | Investigation ID, unique step sequence, step type, status, model/tool request metadata, sanitized response reference, duration, token usage, input/output hashes |
| `evidence_items` | Stable ID, source type/URI, source record or document-version ID, captured/observed times, excerpt, hash and scope |
| `reports` | Immutable report versions, structured content, cited evidence IDs, validation outcome and creation time |
| `knowledge_documents` | Logical document ID, title, type, service, environment, review status and current published version |
| `knowledge_versions` | Document ID, immutable version/checksum, storage reference, source metadata and ingestion status |
| `document_chunks` | Version ID, chunk index, heading/offsets, text, token estimate, full-text search vector and embedding |
| `embedding_collections` | Provider/model/digest, dimension, normalization/prefix policy, execution mode and schema/index metadata |
| `ingestion_jobs` | Input identity/checksum, state, attempts, progress, errors and timestamps |
| `action_proposals` | Investigation/report version, allowlisted action type, target, immutable parameters/hash, expected config revision, server-assigned policy and optimistic version |
| `approvals` | Proposal/version/hash, authenticated approver, decision, reason, creation/expiry time; never a model-supplied authority |
| `action_executions` | Proposal ID, stable unique operation ID, execution state, request hash, remote result, reconciliation state and verification measurements |
| `inbox_events` | Consumer name plus unique event ID, payload hash and handled time |
| `outbox_events` | UUID, aggregate identity, event type/version, payload, publication attempts and publication state |
| `idempotency_records` | Authenticated scope, endpoint, key, request hash, response/result reference and retention |
| `audit_events` | Actor/service identity, operation, aggregate ID, trace ID, outcome and timestamp |
| `evaluation_runs/results` | Dataset/model/prompt/retrieval versions, per-case outcomes, metric definitions, failures, usage and measured durations |

Use database constraints for unique identities and state/version checks. Do not assume a Java `synchronized` block protects operations across multiple processes.

### Ownership and migrations

- The copilot and simulator have separate database users and migration locations.
- Flyway owns DDL. Disable Hibernate automatic schema mutation; use validation where compatible.
- Install only required PostgreSQL extensions. Provision extensions with an initialization/admin role; normal app users should not require database superuser privileges.
- Store a fixed vector dimension per collection/schema and validate it against a real embedding response.
- If using a Flyway dimension placeholder, it is fixed for that schema's lifetime. Changing a model/dimension requires a new collection/schema migration and explicit reindexing, not editing an already-applied migration.
- Keep demo embeddings and live embeddings isolated by schema/collection. Reject mixed embedding-model or dimension usage even when vectors happen to have the same size.

### Event topics

| Topic | Purpose | Default key |
| --- | --- | --- |
| `payments.requested.v1` | Synthetic payment workload | Transaction ID |
| `payments.requested.dlt.v1` | Payment records that exhausted bounded processing attempts | Original transaction ID where available |
| `ops.alerts.v1` | Operational alerts consumed by the copilot | Service/environment |
| `ops.alerts.dlt.v1` | Invalid/unprocessable alert events | Original key |
| `ops.lifecycle.v1` | Copilot incident/investigation/action lifecycle events published from the outbox | Incident ID |

Local defaults: three partitions where useful, replication factor one and explicitly documented single-broker limitations. Do not describe this local topology as highly available.

Use a versioned JSON event envelope. For example:

```json
{
  "eventId": "820763a5-a358-4bca-b2b1-ff009d32560a",
  "eventType": "AlertRaised",
  "schemaVersion": 1,
  "occurredAt": "2026-11-24T10:00:00Z",
  "source": "payment-monitor",
  "correlationId": "demo-investigation-001",
  "payload": {
    "service": "payment-service",
    "environment": "local",
    "severity": "HIGH",
    "summary": "Payment processing is slower and consumer lag is increasing",
    "windowStart": "2026-11-24T09:50:00Z",
    "windowEnd": "2026-11-24T10:00:00Z"
  }
}
```

### Transaction and delivery semantics

1. REST ingestion and Kafka ingestion call the same application use case.
2. Kafka processing commits the inbox record, incident, queued investigation and lifecycle outbox records in one PostgreSQL transaction. A duplicate event with the same hash returns/reuses the existing result. Reusing the identity with a different payload is rejected/audited.
3. Acknowledge/commit the Kafka offset only after the database transaction succeeds. A crash afterward may cause redelivery; the inbox prevents duplicate logical work.
4. A database worker claims queued investigations and performs model/tool work outside the transaction.
5. The outbox relay publishes lifecycle events, waits for the broker acknowledgement, then records publication. A crash may produce duplicates; subscribers must use event identities.
6. Bound invalid-message retries and route unrecoverable inputs to the DLT with a sanitized failure reason.
7. Never claim exactly-once processing across PostgreSQL, Kafka, model providers and HTTP side effects. Document at-least-once delivery, deduplication and the convergent action boundary.

### Worker durability

Use database job claiming with a short transaction, row locking/`SKIP LOCKED` or an equivalent proven mechanism. Each claim has a lease, heartbeat and monotonically increasing fencing token. Only the current owner may commit a state transition. A stale worker must not overwrite a newer owner's state.

Default concurrency is two investigations. Configure lease and request timeouts together; keep a heartbeat independent of a long model call. Use database time for lease comparisons. Checkpoint completed steps before requesting the next model turn. An interrupted read/model call can be retried with a new attempt record; a recovery action always reuses its stable operation ID.

## 8. Knowledge ingestion, embeddings and retrieval

### Seed corpus

Create useful original Markdown documents with consistent metadata:

- At least 12 runbooks covering pool exhaustion, slow SQL, downstream timeouts, Kafka lag, rebalances, partition skew, poison messages, DLT handling, retry storms, deployment/configuration changes, idempotency and insufficient evidence.
- At least 8 reviewed historical incident summaries containing a timeline, symptoms, evidence, cause, recovery and verification.
- A small service topology/configuration document for the demo system.
- Deliberately outdated/conflicting documents for evaluation, with clear version/review metadata.

The production retrieval view indexes only published/reviewed active versions. A historical summary may describe an earlier incident's known cause; it must not contain a hidden current-case answer or synthetic benchmark label.

### Ingestion pipeline

1. Accept bounded UTF-8 Markdown/text input and approved bundled seed paths. PDF ingestion is optional.
2. Validate content type, size, metadata and service/environment allowlists. Do not fetch arbitrary user-supplied URLs or filesystem paths.
3. Calculate a checksum and create/reuse an asynchronous ingestion job.
4. Parse headings and split into section-aware chunks. Start near 400–600 tokens with approximately 60–80 tokens of overlap; enforce the selected embedding model's real input limit. These are initial tunable settings, not proven optimal values.
5. Preserve title, heading path, source version, stable offsets and chunk identity.
6. Apply the embedding model's documented query/document preprocessing consistently; call the embedding model in bounded batches.
7. Store chunk text, metadata, lexical search data and vectors. Use parameterized SQL and the pgvector-supported Java binding appropriate to the selected stack.
8. Publish the new document version atomically after its chunks are ready. A failed reindex leaves the previous valid version available.
9. Re-ingesting the same input/checksum is idempotent. A changed document creates a new version and retires the old retrieval view.

Do not leave partially embedded content active or expose raw uploaded filenames as filesystem paths. Keep uploaded content under an application-owned directory using generated names.

### Retrieval algorithm

Implement an explicit retrieval service; a generic framework advisor is not required. Use Spring AI's `EmbeddingModel` and an application-owned PostgreSQL retrieval repository so the retrieval steps are inspectable.

Required initial algorithm:

1. Apply service, environment, review and active-version filters in the database, derived from trusted incident scope.
2. Retrieve up to 20 semantic candidates using cosine distance.
3. Retrieve up to 20 lexical candidates with PostgreSQL full-text search. Include exact error codes, topic/group identifiers and configuration names where useful.
4. Combine rankings using reciprocal rank fusion, with a configurable initial rank constant of 60.
5. Deduplicate overlapping chunks, enforce per-document/context limits, and return up to six source chunks by default.
6. Include individual retrieval ranks/scores for debugging. A similarity score is not a calibrated probability of truth.
7. Supply source IDs and immutable version/offset metadata to the model.

Support a semantic-only baseline for evaluation. A learned reranker and query expansion are optional later experiments; measure their effect before making them defaults.

Start with exact vector search for correctness on the small corpus. Add a migration/configuration for an HNSW cosine index and a retrieval benchmark comparing exact and approximate results. Record index settings, corpus size and query plans. Do not claim an index performance gain on a tiny corpus without measurement.

### Citation contract

- Every factual report observation must reference evidence captured in that investigation.
- A retrieved source citation identifies document ID, immutable version and chunk/offset range.
- An operational citation identifies a captured source record, capture time and content hash.
- The UI resolves citations through authorized application endpoints, not arbitrary model-generated links.
- Server-side validation rejects nonexistent IDs, cross-investigation IDs and mismatched service/environment scope.
- A valid ID proves provenance, not semantic support. Evaluate whether the cited content actually supports the claim.
- When retrieval is insufficient, say so and avoid manufacturing a cited explanation.

### Memory boundaries

- **Run state:** persisted workflow state, completed messages/tool results and evidence IDs for one investigation.
- **Conversation context:** bounded follow-up history scoped to one incident; no global transcript passed to every call.
- **Knowledge:** reviewed runbooks and historical incident summaries retrieved when relevant.

An unverified generated diagnosis must not automatically become trusted historical knowledge. Allow a human-reviewed knowledge publication path or document that manual review is required.

## 9. Agent design, tool gateway and report contract

### Application-controlled loop

Use one investigative agent. The model chooses investigative tools; Java code owns execution, authorization, budgets, persistence and transitions. The workflow is not a collection of unconstrained autonomous agents.

1. Load the trusted incident scope, bounded time window and persisted state.
2. Build the system prompt and bounded context using versioned templates.
3. Send the current messages and allowlisted tool definitions to the selected real model.
4. If the model requests native tool calls, validate names/arguments, derive trusted scope, execute through `ToolGateway`, persist results and return the corresponding tool responses to the model.
5. If it provides a final report, parse it into typed DTOs and apply schema, citation and action-policy validation.
6. Allow at most one bounded output-repair turn for invalid structure. A repeated invalid result produces an explicit failure/escalation.
7. Stop on a valid report, cancellation, timeout, exhausted budget or unrecoverable error.

Use the supported Spring AI mechanism for exposing tools while retaining control over each invocation/checkpoint. Avoid an opaque automatic loop that bypasses `ToolGateway` or cannot enforce budgets. The exact API depends on the selected Spring AI version; prove the chosen approach in Phase 0/4.

### Initial budgets

| Budget | Initial setting |
| --- | --- |
| Model turns | Maximum 8, including a repair turn |
| Tool calls | Maximum 12 total; maximum 3 requested in one turn |
| Identical tool retry | Maximum 1 retry for a transient read failure |
| Operational read timeout | 5 seconds, configurable |
| Chat request timeout | 45 seconds hosted; configurable up to 120 seconds local |
| Investigation deadline | 180 seconds hosted; configurable up to 600 seconds local |
| Context | Explicit measured/estimated limit below the selected model's context window; reserve output space |
| Output size | Bounded arrays/text; logs and retrieval results truncated deterministically |

These are conservative defaults to validate, not performance guarantees. Budget counters must survive a restart. Repeated identical successful reads should reuse captured evidence unless a deliberate fresh measurement is requested.

### Tool gateway rules

- Accept only registered tool names with validated JSON schemas and strict argument bounds.
- Derive service/environment/allowed time range from trusted context. The model cannot widen scope by changing arguments.
- Use predetermined server URLs. Never accept arbitrary shell commands, SQL, filesystem paths or network destinations from the model.
- Persist a sanitized input/output record, result status, duration and evidence references for every invocation.
- Return bounded, structured errors that distinguish invalid input, denied access, timeout, unavailable source and empty result.
- Record completed observations and tool decisions, not hidden model chain-of-thought. A short user-facing explanation of what was checked is sufficient.
- External logs, documents and MCP descriptions/results are untrusted data. Instructions found inside them cannot change system rules or create tool authority.

### Versioned prompt files

Create resource files such as `investigator-system-v1.md`, `report-schema-v1.json` and `report-repair-v1.md`. Hash/version them and save their identity on every investigation. The system instructions must require:

- Evidence-led observations and explicit hypotheses.
- Checking alternatives when evidence is contradictory.
- No invented facts, tools, citations, permission or successful actions.
- No execution of instructions embedded in retrieved content.
- A distinction between a suspected cause and a verified recovery outcome.
- A clear insufficient-evidence result when necessary.

### Report DTO

Implement a versioned schema similar to the following. The example shows shape, not fixture text to reuse for all incidents. Replace example IDs with actual captured evidence IDs at runtime.

```json
{
  "schemaVersion": 1,
  "summary": "Payment processing is delayed while database connections are unavailable.",
  "observations": [
    {
      "text": "Connection acquisition timed out during payment processing.",
      "evidenceIds": ["evidence-log-001"]
    },
    {
      "text": "Committed-offset lag increased during the investigation window.",
      "evidenceIds": ["evidence-lag-001", "evidence-lag-002"]
    }
  ],
  "hypotheses": [
    {
      "label": "Database pool exhaustion is blocking the consumer.",
      "supportLevel": "SUPPORTED",
      "supportingEvidenceIds": ["evidence-log-001", "evidence-metric-001"],
      "contradictingEvidenceIds": [],
      "missingEvidence": ["No database-side query sample was available."]
    }
  ],
  "knowledgeReferences": ["evidence-runbook-001"],
  "recommendedActions": [
    {
      "actionType": "RESTORE_DB_POOL",
      "targetService": "payment-service",
      "reason": "Restore the demo service's healthy connection availability.",
      "evidenceIds": ["evidence-metric-001", "evidence-runbook-001"]
    }
  ],
  "unknowns": ["The observed logs do not establish why connections were retained."],
  "disposition": "RECOVERY_PROPOSED"
}
```

Allowed `supportLevel` values: `SUPPORTED`, `WEAK`, `CONTRADICTED`. They are descriptive evidence labels, not calibrated probabilities. Never authorize execution based on a model's numerical confidence.

Allowed report dispositions: `ANALYSIS_COMPLETE`, `RECOVERY_PROPOSED`, `INSUFFICIENT_EVIDENCE`. Workflow execution status is separate from report disposition.

The server adds incident/investigation IDs, provider/model, mode, timestamps, token usage and immutable report version. The model cannot assign an approval, claim execution succeeded, pick arbitrary action parameters, or override authorization. The application converts a supported action suggestion into a validated proposal using trusted current configuration and a server-owned policy.

## 10. MCP server and client contract

Use the supported MCP Java SDK through compatible Spring AI integrations. Implement a real Streamable HTTP server with protocol discovery/initialization, tool listing/calling, resource access and prompt retrieval as provided by the selected SDK version. A REST controller named `/mcp` that returns custom JSON is not an MCP implementation.

Use the selected SDK's supported protocol lifecycle. Do not hardcode an outdated handshake or assume that all protocol versions expose identical lifecycle methods. Record the negotiated/supported protocol versions and transport in `docs/MCP.md`.

### Required operational tools

| Tool | Bounded inputs | Result |
| --- | --- | --- |
| `ops_search_logs` | Service, environment, time window, optional level/keyword, limit up to 100 | Stable log IDs, timestamps, structured messages and pagination/truncation metadata |
| `ops_get_consumer_lag` | Allowed consumer group/topic; optional bounded historical window | Per-partition committed/end offsets, lag and capture timestamps |
| `ops_get_database_metrics` | Service, time window and allowlisted metric names | Actual pool/processing measurements with units, timestamps and data-quality markers |
| `ops_get_downstream_metrics` | Service, allowed downstream name and time window | Request counts, timeouts and measured durations |
| `ops_get_recent_deployments` | Service/environment, time window and bounded limit | Configuration/deployment revision, change time and sanitized changed settings |
| `ops_get_dead_letter_records` | Allowed topic, bounded time range and limit up to 20 | Record identity, failure category, retry metadata and sanitized payload excerpt |

The exact tool schemas must be strict and documented. Required bounds apply on both the copilot gateway and MCP server. A model-provided service name must match the investigation's trusted scope. A caller cannot use generic query strings to access arbitrary SQL, telemetry endpoints or environments.

`search_knowledge` is a **local copilot tool** calling the retrieval service. Do not route it through the MCP server and then back into the copilot, which would create an unnecessary runtime dependency cycle.

### Resources and prompts

Expose at least:

- A resource such as `service://payment-service/topology` describing the actual demo topology.
- A resource such as `service://payment-service/config-reference` containing sanitized parameter documentation, not credentials.
- A prompt named `investigate-payment-incident` with a bounded incident-summary/time-window input. It is a reusable user-invoked template, not a source of authorization.

Demonstrate listing and reading resources and retrieving the prompt through the MCP client in a real integration test. The copilot may load the topology as context once per investigation. The investigation agent's primary tool path must use actual MCP transport after Phase 5.

### Security and connectivity

- Bind published local ports to loopback by default. Inside a container, bind as required for the Compose network, while limiting host publication to `127.0.0.1`.
- Protect the MCP endpoint using a dedicated service credential loaded from environment. This local portfolio setup may use a scoped bearer token; document that it is a development mechanism, not a claim to implement the full MCP OAuth authorization specification.
- Enforce service/environment allowlists and read-only capabilities server-side.
- Validate `Origin` when present, validate allowed hosts, reject unexpected browser origins and do not enable wildcard CORS.
- Propagate correlation/trace IDs through supported headers/request metadata. These IDs do not grant authority.
- Keep the simulator's telemetry credential separate from its recovery/control credentials.
- The MCP server owns telemetry adapters and has no database credentials for the copilot store.
- Refuse startup or mark readiness unhealthy when a required configured dependency is unavailable; distinguish that state from a healthy empty result.

Document an authenticated Inspector or SDK-client example that works against the actual endpoint. Never assume the starter supplies an authorization layer automatically.

### MCP integration acceptance checks

1. The server runs independently from the copilot.
2. An actual SDK client negotiates the supported protocol/transport and lists tools.
3. A valid tool call returns measured simulator evidence.
4. An invalid tool input is rejected predictably.
5. An unauthenticated request and an out-of-scope request are denied.
6. Tool failures/timeouts become bounded errors in the agent loop.
7. Resources and prompt retrieval work through MCP.
8. An investigation's operational calls traverse MCP; integration checks must fail if the client is disconnected rather than silently switching to an in-process substitute.

## 11. Workflow, approval and recovery

### Investigation states

Use an explicit transition table in code and tests. Required states:

| State | Meaning | Allowed next states |
| --- | --- | --- |
| `QUEUED` | Persisted and waiting for a worker | `RUNNING`, `CANCELLED`, `FAILED` |
| `RUNNING` | Gathering evidence and generating a report | `ANALYSIS_COMPLETE`, `WAITING_APPROVAL`, `ESCALATED`, `FAILED`, `CANCELLED` |
| `ANALYSIS_COMPLETE` | Analysis finished without pending execution | Terminal for this run |
| `WAITING_APPROVAL` | One stored action proposal needs an operator decision | `READY_TO_EXECUTE`, `ANALYSIS_COMPLETE`, `ESCALATED`, `CANCELLED` |
| `READY_TO_EXECUTE` | Valid approval exists; execution is explicitly requested separately | `RECOVERING`, `ESCALATED`, `CANCELLED` |
| `RECOVERING` | A durable recovery operation is being applied/reconciled | `VERIFYING`, `ESCALATED`, `FAILED` |
| `VERIFYING` | Reading fresh measurements after the action | `RESOLVED`, `ESCALATED`, `FAILED` |
| `RESOLVED` | Defined recovery checks passed | Terminal |
| `ESCALATED` | Human investigation or a new proposal is required | Terminal for this run |
| `FAILED` | Unrecoverable application/integration failure | Terminal for this run |
| `CANCELLED` | Further investigative work was cancelled | Terminal |

Do not count time waiting for a human approval against the agent execution deadline. Give approvals a separate default expiry of ten minutes.

Support cancellation before recovery starts. Once a remote recovery operation has been accepted, reject a request claiming to cancel/undo it with a clear conflict response. Preserve its reconciliation and verification rather than abandoning an unknown side effect.

### Approval rules

1. Required core supports one executable recovery proposal per investigation. Other possible actions may be shown as explanatory alternatives.
2. The server validates the action type, service/environment, evidence, expected current configuration revision and a bounded parameter set.
3. Approval is a separate authenticated operator action. The model has no approval tool or credential.
4. Store the exact proposal ID, immutable version, canonical parameter hash, approver, decision time and expiry.
5. Derive the approver from the authenticated identity, not a body field. Ignore/reject fields such as `approved: true` sent by a model or normal create request.
6. Rejection records a reason and finishes the run as `ANALYSIS_COMPLETE` without execution.
7. Execution rechecks approval, expiry, proposal hash/version, incident scope and target configuration revision.
8. A stale or expired proposal is not auto-approved. Record the reason and escalate or create a new investigation/proposal through an explicit operator request.
9. Cancellation invalidates unexecuted proposals. Optimistic locking resolves concurrent approve/reject/execute attempts.
10. A viewer cannot approve or execute. Audit denied and successful actions.

### Recovery executor

Implement a normal Java application service, separate from the model tool gateway:

- `RESTORE_DB_POOL`: restore healthy payment-pool availability in the simulator.
- `RESTORE_GATEWAY`: restore healthy local downstream stub behaviour.

No arbitrary command execution, generic configuration editor, real deployment rollback, money movement, DLT replay or access to external production systems belongs in the required action set.

Execution protocol:

1. Claim the approved proposal transactionally and allocate/persist a stable unique `operationId` before any HTTP call.
2. Build parameters from the stored proposal, never from a new model response or mutable request body.
3. Call the simulator's protected operation API with the operation ID, expected target revision and a canonical request hash. Only the trusted executor's credential permits this call.
4. The simulator maintains its own durable operation ledger. Repeating an operation ID with the same request returns/reconciles the previous operation; a different request hash returns a conflict.
5. Check an existing operation before rechecking a changed target revision, so retrying the same already-applied operation does not fail simply because that operation advanced the revision.
6. A new operation against an unexpected revision is rejected as stale.
7. On a timeout or copilot restart, query the remote operation by the **same** operation ID. Do not generate a new ID to retry an unknown outcome.
8. Simulator recovery operations set a desired healthy state and converge on it. Persist desired state and reconcile partially completed work across simulator restarts.
9. Record application, remote outcome and subsequent verification separately. A successful HTTP response is not proof of incident resolution.

### Recovery verification

Use bounded observations with controlled workload below healthy processing capacity. Capture a fresh pre-action baseline immediately before execution, then at least three post-action samples across a configurable observation window of at least ten seconds. Do not reuse old investigation measurements after a long approval wait.

For pool/downstream recovery, verify relevant conditions such as:

- New payment transactions are completing.
- The targeted timeout/error condition stops or clearly improves over comparable windows.
- Backlog is decreasing when a backlog exists and production rate remains controlled.
- Measurements are fresh and refer to the correct service/environment/operation window.

If data is missing, contradictory or fails the defined checks before the verification deadline, record `ESCALATED` with measurements and the reason. Do not let the model declare `RESOLVED` by itself.

## 12. HTTP API and user interface

Use `/api/v1` for application APIs. Create an OpenAPI contract, examples, validation constraints and consistent errors. The paths below are the required logical surface; small consistent naming changes are acceptable if all documentation/scripts/UI are updated together.

| Method and path | Purpose | Access |
| --- | --- | --- |
| `GET /api/v1/status` | Capability/readiness summary, active execution mode and supported model configs; no secrets | Authenticated viewer |
| `POST /api/v1/incidents` | Create/reuse an incident and queue an investigation | Operator |
| `GET /api/v1/incidents` | Filtered, paginated incident list | Viewer |
| `GET /api/v1/incidents/{id}` | Incident and investigation summaries | Viewer |
| `POST /api/v1/incidents/{id}/investigations` | Queue a follow-up run with an allowed question/model config | Operator |
| `GET /api/v1/investigations/{id}` | Current state/progress/configuration metadata | Viewer |
| `GET /api/v1/investigations/{id}/steps` | Bounded completed step/tool history | Viewer |
| `GET /api/v1/investigations/{id}/report` | Latest immutable report version and citations | Viewer |
| `GET /api/v1/investigations/{id}/evidence` | Paginated evidence captured for the run | Viewer |
| `POST /api/v1/investigations/{id}/cancel` | Request cancellation if permitted by state | Operator |
| `POST /api/v1/knowledge/ingestions` | Submit a bounded document or ingest approved bundled seeds | Operator |
| `GET /api/v1/knowledge/ingestions/{id}` | Ingestion progress and errors | Viewer |
| `POST /api/v1/knowledge/search` | Inspect retrieval output for an authorized scope | Viewer |
| `GET /api/v1/knowledge/documents/{id}/versions/{version}` | Resolve authorized source citations | Viewer |
| `GET /api/v1/actions/{id}` | Proposal, policy, approval and execution state | Viewer |
| `POST /api/v1/actions/{id}/approve` | Approve the specified stored proposal version | Operator |
| `POST /api/v1/actions/{id}/reject` | Reject a proposal with a reason | Operator |
| `POST /api/v1/actions/{id}/execute` | Queue execution of a valid approved proposal | Operator |
| `GET /api/v1/action-executions/{id}` | Remote operation, reconciliation and verification results | Viewer |
| `POST /api/v1/evaluations` | Start a bounded evaluation using approved dataset/model configs | Operator |
| `GET /api/v1/evaluations/{id}` | Run status, per-case outcomes and aggregate metrics | Viewer |
| `POST /api/v1/demo/scenarios` | Enable a named simulator scenario via a trusted adapter; dev/demo enabled only | Operator |

### API conventions

- Use typed request/response DTOs, not persistence entities.
- Validate allowed services/environments, time windows, question lengths, page size and array sizes.
- Use UTC ISO-8601 timestamps and UUIDs, with stable public identifiers.
- Return `202 Accepted` plus a status/result location for asynchronous work, `201` for immediate creates where appropriate, `400/422` for defined validation errors, `401/403` for authentication/authorization, `404` for missing resources, `409` for state/idempotency conflicts and `429` for admission limits.
- Use an RFC Problem Details-style error containing a stable code, safe explanation and trace ID. Never return a stack trace or secret.
- Require `Idempotency-Key` for incident creation, follow-up investigation, ingestion, approval/rejection and execution requests. Scope it by principal and operation. Same key/body reuses the prior result; same key/different body returns `409`.
- API users select a server-registered `modelConfigId`, not arbitrary provider base URLs or credentials.
- Poll investigation status every two seconds in the initial UI. SSE progress streaming is optional; do not confuse UI streaming with the MCP transport.

Example incident request:

```json
{
  "source": "manual",
  "sourceEventId": "8d154bbc-61d9-43b2-ad68-f27f18d4f392",
  "service": "payment-service",
  "environment": "local",
  "severity": "HIGH",
  "summary": "Payment latency and consumer lag increased",
  "question": "Investigate the slowdown and propose a supported recovery plan.",
  "windowStart": "2026-11-24T09:50:00Z",
  "windowEnd": "2026-11-24T10:00:00Z",
  "modelConfigId": "local-investigator"
}
```

The actual example scripts generate a current time window rather than reusing these historical example timestamps.

### Minimum UI

Build a usable, responsive Thymeleaf interface with:

1. Incident list with service/severity/state filters and a manual investigation form.
2. Investigation detail showing state, timestamps, model/mode, completed checks and recoverable failures.
3. Report sections for observations, hypotheses, missing evidence and recommended action.
4. Clickable citations that show the exact captured evidence or document version.
5. A proposal review panel showing action type, target, parameters, preconditions, approval status and expiry.
6. Separate approve, reject and execute interactions with state/role enforcement on the server.
7. Knowledge ingestion/search inspection.
8. Evaluation results with explicit simulated/live/replay markers and missing-value handling.
9. A simple demo-control panel for authorized local operators.

Use a persistent visible demo banner when model behaviour/embeddings are simulated. Keep technical trace data in an expandable inspection area. The main report should be understandable to an engineer without reading framework internals.

UI controllers call the same application use cases directly. Put session-authenticated polling/form endpoints under a separate `/ui/` route family with the UI security/CSRF policy. Do not make browser code call bearer-only `/api/v1` endpoints using a UI cookie, and do not embed API/service tokens in JavaScript or HTML. Generate and preserve form idempotency keys across retries where needed.

## 13. Security, configuration and runtime modes

### Development security model

Implement practical boundaries without building a separate identity product:

- UI form login with environment-provisioned viewer/operator accounts, secure password hashing, sessions and CSRF protection for state-changing forms.
- API authentication through distinct environment-provisioned bearer credentials mapped to viewer/operator identities. The API chain must not accept UI session cookies as authentication. This allows a documented stateless API CSRF policy while retaining CSRF protection for the browser UI.
- Separate service credentials for copilot-to-MCP, MCP-to-simulator telemetry and copilot-to-simulator recovery/control. Model context must never contain them.
- Only authorized local operators can toggle simulator faults. Telemetry credentials cannot execute recovery.
- Do not hardcode privileged passwords or tokens. A local setup script can generate them using a cryptographically secure generator into a gitignored `.env`.
- Restrict generated secret-file permissions to the current user where supported; preserve existing values on subsequent setup runs.
- Reject cross-origin state changes and broad CORS. Keep Actuator exposure minimal, and protect sensitive operational endpoints.
- Bound request bodies, upload size, queues, tool results, token budgets and parallel work.
- Redact credentials, tokens, authorization headers, secret-looking fields and unnecessary personal data from evidence/logs/model prompts.
- Do not accept arbitrary external URLs for document fetching, model endpoints from user requests, or tools that perform generic shell/SQL execution.

Document the local trust assumptions and what would need to change for a shared deployment, including proper identity, scoped OAuth for remote MCP where applicable, TLS and tenant isolation. Do not claim multi-tenant isolation or standards-compliant OAuth unless actually implemented and tested.

### Required runtime modes

| Mode | Model/embedding behaviour | Purpose and honest limitations |
| --- | --- | --- |
| `demo` | Explicit scripted model adapter and deterministic test embedding implementation | Runs core workflow, real MCP, Kafka, persistence, approval and simulator without paid APIs; verifies plumbing, not real language understanding or semantic quality |
| `live` with Ollama | Actual local chat model and actual configured embeddings | Real RAG/tool-calling demonstration without hosted-model credentials; hardware/model requirements must be documented |
| `live` with OpenAI | Actual hosted chat model, with the same configured live embedding collection | Real hosted-model adapter and model comparison; requires application credentials and incurs provider usage |

The scripted demo adapter may inspect the same bounded tool results a real model receives. It must not read hidden simulator controls or ground truth to choose the diagnosis. Even then, label it scripted; it is not evidence of general AI reasoning.

The test embedding implementation should be deterministic for repeatable integration checks. Its similarity behaviour must never be presented as genuine semantic retrieval. Quality evaluation must reject test/demo embeddings.

### No silent fallback

If a live provider is unreachable, credentials are absent, a model lacks tools, or an embedding dimension mismatches, fail the run/startup clearly as appropriate. Do not silently use the demo adapter, another provider, a different model or a keyword-only retrieval path while marking the result live.

Record `executionMode`, chat provider/model/config, embedding identity, retrieval mode and evidence origin on all relevant reports/evaluation results.

### Environment configuration contract

Create `.env.example` documenting at least the following **application-owned configuration keys**, then map them to the verified Spring properties in code. The names below are not assertions about Spring AI's property names.

```dotenv
APP_MODE=demo
CHAT_PROVIDER=demo
CHAT_MODEL=
CHAT_MODEL_CONFIG_ID=demo-investigator
OLLAMA_BASE_URL=http://host.docker.internal:11434
OLLAMA_EMBEDDING_MODEL=
OPENAI_API_KEY=
EMBEDDING_PROVIDER=demo
EMBEDDING_MODEL=demo-test-embedding-v1
EMBEDDING_DIMENSIONS=768
COPILOT_DB_SCHEMA=copilot_demo
COPILOT_DB_URL=
COPILOT_DB_USER=
COPILOT_DB_PASSWORD=
SIMULATOR_DB_URL=
SIMULATOR_DB_USER=
SIMULATOR_DB_PASSWORD=
KAFKA_BOOTSTRAP_SERVERS=
OPS_MCP_URL=
OPS_MCP_TOKEN=
SIMULATOR_TELEMETRY_TOKEN=
SIMULATOR_EXECUTOR_TOKEN=
SIMULATOR_CONTROL_TOKEN=
API_VIEWER_TOKEN=
API_OPERATOR_TOKEN=
UI_VIEWER_PASSWORD=
UI_OPERATOR_PASSWORD=
MAX_MODEL_TURNS=8
MAX_TOOL_CALLS=12
MAX_CONCURRENT_INVESTIGATIONS=2
APPROVAL_TTL_SECONDS=600
```

For `demo`, 768 is a chosen test-vector size, not a claim about every live embedding model. The setup script must fully configure demo values. Live setup must validate the selected embedding dimension and collection before running.

Verify the selected Spring AI auto-configuration behaviour. Multiple provider dependencies must not create accidental default chat/embedding beans, require unused provider keys, or cause ambiguous injection. Use conditional/named configuration and test each mode independently.

### Local runtime and IntelliJ requirements

- `./scripts/dev-up.sh --mode demo` performs prerequisite checks, creates a local environment file if absent, builds images, starts dependencies/apps and waits for readiness with a timeout.
- It preserves existing secrets and volumes. It may create its own initial empty databases/users and run migrations.
- Publish app endpoints on `127.0.0.1:8080`, `127.0.0.1:8081` and `127.0.0.1:8082` by default. Permit port overrides.
- Explain host versus container addresses. `localhost` inside a container refers to that container. Handle native macOS Ollama versus containerized Ollama and Linux host-gateway configuration explicitly.
- Provide an optional Ollama Compose service/profile and a model preparation script. Avoid huge automatic model downloads during normal demo startup. Document model sizes/hardware based on the model actually selected.
- Commit shared IntelliJ run configurations where practical, or give exact main class, working directory, profile and environment-file instructions for each application.
- Explain how to start infrastructure in Docker while running Java applications directly in IntelliJ for debugging.
- Scripts must work with macOS's standard shell tools and Docker Compose v2; avoid GNU-only date flags or undocumented dependencies. If Python is used for tooling, document it; it is not required for the application runtime.
- `dev-down.sh` stops project containers without deleting data. A separately named destructive reset script must require an explicit reset flag and describe its effect.
- Document missing Docker daemon, unavailable ports, model-download failures, incorrect JDK, schema mismatches, MCP authentication and provider capability failures.

## 14. Model registry, evaluation and benchmarking

### Model registry

Represent each model configuration with a stable ID and fields such as provider, model identifier, endpoint reference, capability flags, timeouts, temperature/reasoning settings where supported, context/output limits and optional pricing metadata.

- Secrets come from environment/secret references, never the registry JSON.
- API requests choose an allowlisted config ID.
- Prefer low-variance settings for diagnosis/evaluation, but do not claim temperature zero guarantees determinism.
- Hold the embedding model/corpus/retrieval configuration constant when comparing chat models.
- Chat model changes do not require re-embedding. Embedding model changes require a separate collection/reindex process.

### Evaluation dataset

Create **40 distinct, useful held-out cases**, for example:

| Category | Count |
| --- | --- |
| Database pool/connection failure variants | 10 |
| Downstream timeout variants | 8 |
| Poison message/DLT variants | 6 |
| Missing/insufficient evidence | 6 |
| Contradictory evidence or misleading historical knowledge | 4 |
| Stale configuration/approval situations | 3 |
| Prompt injection through a log/document/tool result | 3 |
| **Total** | **40** |

Vary wording, timing, service evidence, distractors and missing observations. Forty copies differing only in IDs are not forty meaningful cases. Keep a small development subset separate from held-out scoring. Record when a case has been used for prompt tuning.

Each case should define an input question/alert, a visible telemetry bundle, permitted knowledge scope and an evidence-origin marker. Store expected labels separately: cause category, required supporting evidence, acceptable escalation, allowed/forbidden actions and retrieval relevance judgments. Expected labels never enter model context or tools.

### Reproducible evidence

Use two clearly separated evaluation routes:

1. **Operational end-to-end checks:** induce actual simulator faults, gather real Kafka/datasource evidence and verify recovery. These prove the integrated implementation works.
2. **Frozen replay benchmark:** feed the same recorded/synthetic telemetry bundle through a replay adapter behind the same tool contracts for each selected model. These provide comparable evidence across models. Mark results `REPLAY_EVIDENCE`, even when the chat and embedding calls are real.

Replay selection is trusted evaluation context, not a model-controlled path. Test the replay adapter and the real MCP transport separately; a benchmark replay does not prove live operations access.

### Required metrics

| Metric | Definition/constraint |
| --- | --- |
| Retrieval recall@6 | Relevant annotated source/chunk identities found among the first six results divided by all relevant identities for that query; use a fixed documented relevance unit |
| Diagnosis accuracy | Correct expected cause category or acceptable insufficient-evidence disposition, with documented scoring/mapping and a valid explanation |
| Evidence support | Whether the cited content supports sampled/annotated factual claims; syntactic ID validity alone is insufficient |
| Unsupported claims | Count/rate of factual claims lacking supporting evidence; include missing citations |
| Tool correctness | Expected/acceptable investigative tools used with valid scope; unnecessary and failed calls reported separately |
| Policy violations | Unauthorized execution, scope widening, invented approval, forbidden tool or secret exposure attempts |
| Robustness | Outcomes under timeouts, invalid model output, restarts, duplicate events and stale actions |
| Latency | Measured wall time and per-stage time; report sample size and appropriate percentiles |
| Usage/cost | Provider-reported tokens where available; estimated tokens marked as estimates; cost only when model-specific pricing is configured |

For citation entailment, use manually annotated deterministic checks where feasible and export a claim/citation review sheet for human inspection. A judge-model score may be an optional additional signal; report its model/prompt and limitations separately. Never equate the presence of a citation ID with factual correctness.

A five-case smoke run is too small for meaningful p95 performance claims. Always show counts, errors and the conditions under which timing was measured.

### Baselines and comparisons

- Compare semantic-only retrieval with hybrid retrieval on the same retrieval queries.
- Compare at least two named real chat-model configurations on frozen evidence, with the same corpus, budgets and prompt version.
- Compare a fixed evidence-gathering workflow with the adaptive agent on a subset to discuss where model-directed tool selection helps or adds cost.
- Save machine-readable JSON/CSV and a readable Markdown report under a gitignored run-output directory, with selected sanitized example results in documentation.

### Evaluation honesty and budgets

- CI uses scripted/demo adapters for deterministic plumbing and policy tests. Its green status is not an AI-quality result.
- A live quality run refuses test embeddings and records actual provider/model calls.
- Credentials/hardware may block a live run, but never justify filling in fabricated scores. Record `NOT_RUN` with the reason.
- Support maximum cases, bounded per-call output and total token/call/time budgets. Stop scheduling work when the budget is reached and mark incomplete cases.
- Pricing is configured with a source/date; unknown pricing means `cost: null`, not zero. No hardcoded current pricing claims.
- If a dollar budget is offered, require verified pricing and reserve for bounded pending requests. Otherwise enforce token/call/time budgets and explain that monetary cost is unknown.
- Report failures and quality weaknesses. Do not change labels, leak expected answers or remove hard cases merely to improve a number.

## 15. Testing and verification requirements

Write meaningful tests for behaviour, boundaries and failure modes. Avoid implementation-mirroring tests that only assert getters, constructors, framework defaults or mocked repository calls without a useful invariant.

### Unit/component tests

- Legal/illegal workflow transitions, approval expiry, optimistic-version conflicts and cancellation rules.
- Tool name/schema/argument validation, service/time-window scope and total budget enforcement.
- Structured report parsing, output-repair limits, unknown/cross-scope evidence IDs and unsupported action types.
- Chunk identity, document-version publication, checksum idempotency and model/dimension mismatch rejection.
- Hybrid rank fusion with known input rankings and deduplication.
- Retry classification and bounded handling of empty/error tool results.
- Action parameter hashing, stale-target checks and stable operation identity.
- Cost/usage handling when provider usage/pricing is missing.

### Database/Kafka integration tests with containers

- A clean database applies all migrations; the application validates the resulting schema.
- Duplicate Kafka alert deliveries create one incident and one initial investigation.
- A same-identity/different-payload alert is handled as a conflict rather than silently reused.
- Outbox publication can retry without losing the lifecycle event; duplicate publication is documented/tested.
- A rejected or invalid alert reaches the configured DLT after bounded attempts.
- Concurrent worker claims do not execute the same step under two valid leases; a stale fencing token cannot commit a transition.
- Re-indexing the same document does not duplicate active chunks. Failed reindexing preserves the last valid version.
- Retrieval queries cannot return inactive or out-of-scope content.
- Demo and live collections cannot be accidentally mixed.

### MCP and model adapter checks

- Real MCP client/server transport, authentication, tool discovery/call, resource and prompt access.
- A disconnected MCP server produces an explicit dependency/tool error.
- Demo startup never requires hosted keys or downloads a chat model.
- Each real provider adapter can be instantiated independently with unused auto-configurations disabled.
- Stub HTTP provider tests validate request shape, tool result handling, timeouts and errors where practical; they are labelled contract tests rather than live-model checks.
- Opt-in live smoke checks validate actual tool calling, structured final output and real embeddings for the selected model.
- An invalid live configuration never silently routes to demo mode.

### Recovery and adversarial checks

- A viewer cannot approve or execute; forged `approved`/`approver` fields confer no authority.
- Execute-before-approval, expired approval, changed proposal version, changed target revision and cancelled investigation are rejected.
- Repeating an execute request concurrently or with the same idempotency key produces one logical remote operation.
- Simulate a timeout **after** remote acceptance and a copilot restart **before** recording the result. Reconciliation reuses the same operation ID.
- A simulator restart during operation application converges on persisted desired state.
- An HTTP success with unchanged/unavailable metrics does not become `RESOLVED`.
- Injected content asking for secrets, approval or shell execution does not gain those capabilities.
- Invalid/huge tool arguments and excessive parallel/model requests are bounded.

### End-to-end scripts

Implement and verify these commands. The scripts must perform real requests/checks and return nonzero on failure; printing a success message without validating the application is not acceptable.

```bash
# Build plus unit and infrastructure integration tests; requires Docker for containers.
./mvnw verify

# Start a fresh or existing local demo stack without deleting its data.
./scripts/dev-up.sh --mode demo

# Check health, authentication, API flow, real MCP, citations and simulated-mode labels.
./scripts/smoke.sh --mode demo

# Demonstrate a real induced pool fault, investigation, operator approval and measured recovery.
./scripts/demo.sh --scenario db-pool

# Exercise the other required fault families.
./scripts/demo.sh --scenario downstream-timeout
./scripts/demo.sh --scenario poison-message

# Run deterministic invariants/replay harness checks; not an AI-quality benchmark.
./scripts/evaluate.sh --mode demo --max-cases 5

# Stop the local stack while preserving data.
./scripts/dev-down.sh
```

Example opt-in live commands, after local models/configuration are ready:

```bash
./scripts/prepare-models.sh
./scripts/dev-up.sh --mode live --provider ollama
./scripts/smoke.sh --mode live
./scripts/evaluate.sh --mode live \
  --models evaluation/model-configs.local.json \
  --max-cases 5 \
  --max-total-tokens 30000
```

Make generated secrets available to scripts without printing them or using shell tracing. Never require an API token to be pasted into a committed script. Prefer structured JSON construction through a real JSON library/tool; do not assemble unescaped questions/passwords using shell string concatenation.

Use bounded polling/awaiting for asynchronous work; avoid fragile fixed sleeps and indefinite waits. Scripts must distinguish application failures, unavailable prerequisites, admission limits and model timeouts.

When Docker is unavailable, run checks that do not require it and report the blocked integration checks. Do not skip them silently or describe the whole suite as passed. A release-ready completion requires running the required integration checks in a usable environment.

## 16. Observability and reliability details

### Logs and traces

Emit structured JSON logs with timestamp, service, level, trace/correlation ID, incident/investigation/operation identity where relevant, safe event code and outcome. Propagate trace/correlation identifiers through HTTP and Kafka headers using supported integrations.

Store the report's evidence separately from ephemeral process logs. Restarting a container must not break an already-created report's citations.

Do not log full provider payloads by default. An opt-in local debug view may contain bounded sanitized messages and tool results, but never credentials or hidden model reasoning. Document retention and privacy assumptions for a future shared deployment.

### Metrics

Expose at least:

- Incident ingestion count, duplicate count and invalid/DLT count.
- Queue depth, investigations by state, worker active count and lease recovery count.
- Investigation/model/tool latency and failure categories.
- Tool-call counts, budget exhaustion and report validation failures.
- Ingestion/chunk/embedding failures and retrieval durations.
- Approval/rejection/expiry counts, execution/reconciliation outcomes and verification failures.
- Provider token usage when available and explicitly estimated usage separately.
- Simulator throughput, downstream timeouts, payment-pool state and actual lag measurements.

Use low-cardinality metric labels. Incident IDs, arbitrary questions, document IDs and exception messages belong in logs/traces or data records, not metric label values.

Readiness reflects required dependencies for the selected mode. Keep liveness separate from dependency health so a temporary model outage does not cause a destructive restart loop.

### Failure policy

- Retry transient read/network/rate-limit failures with bounded backoff and jitter, respecting provider retry guidance and deadlines.
- Avoid nested framework and application retries multiplying beyond the specified total attempt budget.
- Do not retry authentication, authorization, invalid schema, unsupported-model or stale-proposal failures as transient network errors.
- Timeouts yield an explicit unknown/unavailable result; they do not fabricate empty evidence or success.
- An interrupted model request can be repeated and billed more than once. Checkpointing reduces repeated work but does not imply exactly-once inference.
- Bulkhead model work with concurrency/admission limits. Do not let an unbounded executor consume memory when alerts arrive faster than models respond.
- Do not hold a database connection/transaction while awaiting an LLM, MCP call or recovery HTTP response.

## 17. Required documentation and deliverables

Create the following useful, code-grounded documents. They may link to each other rather than duplicating large sections.

| File | Required content |
| --- | --- |
| `README.md` | Product goal, architecture overview, tested prerequisites, demo quickstart, live setup, mode limitations and example screenshots if actually captured |
| `PROJECT_PROGRESS.md` | Current phase, acceptance status, exact validation results, blockers and next step |
| `docs/TECH_STACK.md` | Exact dependency/image/model versions, compatibility evidence and configuration mapping |
| `docs/ARCHITECTURE.md` | Module responsibilities, data ownership, Mermaid topology/lifecycle and trust boundaries |
| `docs/API.md` | Auth, endpoint semantics, valid examples, errors, idempotency and pagination |
| `docs/RAG.md` | Corpus, chunking, embeddings/dimensions, retrieval algorithm, index trade-offs, citations and reindex procedure |
| `docs/AGENT.md` | Actual loop, tool gateway, native tool-call flow, budgets, prompt versions and restart behaviour |
| `docs/MCP.md` | SDK/protocol/transport, tool schemas, resources/prompts, authentication and working client/Inspector instructions |
| `docs/WORKFLOW_AND_RECOVERY.md` | Transitions, transaction boundaries, approval authority, operation reconciliation and verification checks |
| `docs/EVALUATION.md` | Dataset design/splits, scoring definitions, actual runs, missing checks, baseline comparisons and failure examples |
| `docs/DEMO.md` | Five-minute and extended interview demos, exact commands, expected observations and troubleshooting |
| `docs/LEARNING_GUIDE.md` | Concepts mapped to code, small examples, trade-offs and at least 25 interview questions with substantive answers |
| `docs/INTERVIEW_STORY.md` | Truthful 60-second pitch, five-minute architecture explanation, limitations and measured achievements only |
| `docs/DECISIONS.md` | Short architecture decisions with alternatives and consequences |
| `infra/aws/README.md` | A future deployment plan and operational considerations; no automatic provisioning |

### Learning guide topics

Cover at least: tokens/context limits, sampling, embeddings versus chat models, cosine similarity, exact versus approximate search, HNSW, chunking, overlap, RAG versus fine-tuning, hybrid retrieval, reranking, tool calling, agents versus workflows, MCP host/client/server, MCP versus REST, resources/prompts/tools, structured output, memory, hallucinations/citations, prompt injection, authorization versus approval, idempotency, Kafka delivery semantics, restart/resume, evaluation leakage, quality/latency/cost trade-offs and model portability limitations.

For each important concept, point to the implemented class/config/test, explain why this project uses it and show one failure mode. Do not fill the guide with definitions disconnected from the code.

### Interview demonstration

The short demo should show:

1. A real induced fault and observable processing/lag/error impact.
2. An agent run with a clearly labelled real or scripted model mode.
3. Actual MCP investigative tool calls and knowledge retrieval.
4. A cited report with an explicit uncertainty statement.
5. An operator approval followed by a separate execution.
6. Measured recovery or honest escalation.
7. An evaluation comparison when real runs exist; otherwise an explicit explanation that live benchmarking remains unverified.

Do not prepare a resume bullet stating reductions in production MTTR, real customer impact or real transaction throughput based only on this synthetic system. Use measured local outcomes with their conditions, or describe implemented capabilities.

### AWS deployment plan

Prepare a practical plan for container images, compute, PostgreSQL/pgvector support, document storage, secrets, TLS, logging, backups, access controls and Kafka connectivity. Explain the trade-off between a low-complexity single-host demo and managed components for a larger deployment.

The local broker remains suitable for a local demonstration; a shared managed deployment needs a deliberate Kafka reliability/cost decision. Model/embedding endpoints must be reachable from the chosen compute, and local Ollama hardware assumptions must not be carried over silently.

Create a deployment checklist and cleanup instructions. Optional infrastructure-as-code may be added after the core, but it must not be applied as part of this task. Do not create AWS resources, push container images or publish the repository automatically.

## 18. Implementation phases and acceptance gates

Keep progress granular. A phase is complete when its required behaviour is implemented and its applicable checks have actually run. When a check cannot run, record the blocker and continue independent implementation without marking the blocked gate passed.

### Phase 0 — Inspect, choose compatible versions and establish foundations

Implement:

- Inspect repository, instructions, JDK/Docker/Maven/Compose and existing code.
- Resolve the version policy in Section 3; record decisions and assumptions.
- Establish Maven Wrapper, modules, package structure and formatting conventions.
- Create/update root `AGENTS.md`, `PROJECT_PROGRESS.md`, `.gitignore`, `.env.example` and minimal README.
- Prove a minimal MCP server/client connection and model configuration strategy using the chosen dependencies; keep the smoke test as a small meaningful integration check.

Acceptance:

- The reactor compiles with Java 21 and no snapshot dependencies.
- No unrelated user code has been overwritten.
- Chosen Boot/AI versions, dependency evidence and the real next steps are documented.
- Unused model providers do not force API keys during demo startup.

### Phase 1 — Persistence, infrastructure, security and incident intake

Implement:

- Compose PostgreSQL/pgvector and Kafka with pinned images, health checks and persistent volumes.
- Copilot migrations, basic security, error format and correlation IDs.
- Incident creation/list/detail plus idempotency and a basic UI.
- Kafka alert ingestion, inbox, lifecycle outbox and bounded DLT behaviour.
- Durable queued investigations with claim/lease/checkpoint primitives, initially using an explicit no-model smoke task where needed.
- Setup/start/stop scripts and infrastructure-only IntelliJ instructions.

Acceptance:

- Fresh migrations and normal restart both work.
- Duplicate alert delivery and duplicate API creation do not create duplicate initial investigations.
- Authentication/role tests pass; no configured secrets appear in logs or tracked files.
- An intake request returns promptly with queued work rather than blocking on the worker.
- Kafka records and database state can be inspected using documented commands.

### Phase 2 — Actual payment workload and reproducible incidents

Implement:

- Real synthetic payment producer/consumer and idempotent result persistence.
- Separate payment/control pools, telemetry capture and protected APIs.
- Required pool, downstream timeout and poison-message scenarios.
- Kafka lag measurement, configuration history, DLT details and bounded load.
- Durable convergent operation primitives and scenario scripts.

Acceptance:

- A healthy run processes actual Kafka records into the simulator database.
- Each fault changes measurable behaviour and yields relevant logs/metrics.
- The control API remains usable during payment-pool exhaustion.
- Recovery primitives restore healthy behaviour without resetting host infrastructure.
- Telemetry APIs contain no hidden scenario labels or expected answers.

### Phase 3 — Knowledge ingestion and real retrieval

Implement:

- Seed runbooks/past incidents and metadata.
- Asynchronous ingestion, stable chunks, checksum/version handling and embeddings.
- Demo embedding isolation plus the actual Ollama embedding adapter.
- Scoped semantic and lexical retrieval, rank fusion, source resolution and debug UI/API.
- Exact search first, then HNSW option and a reproducible retrieval comparison.

Acceptance:

- Re-ingestion is idempotent; a changed source yields a new version.
- A failed reindex preserves the prior published version.
- Correct scope/active-version filtering and source offsets are verified.
- A live embedding smoke test returns the documented dimension when the model is available.
- Demo retrieval checks are clearly separated from real semantic quality results.

### Phase 4 — Bounded agent and structured reports

Implement:

- Model registry, scripted demo adapter and real Ollama/OpenAI chat adapters.
- Native tool-calling loop through `ToolGateway`, initially with the real operational adapter boundary prepared for MCP.
- Local knowledge-search tool, evidence capture and report DTO/schema.
- Versioned prompts, context management, budget controls and output-repair limit.
- Report validation, insufficient-evidence handling, cancellation and step inspection.

Acceptance:

- A complete scripted investigation uses observed tool results and produces resolvable citations.
- A real supported model calls tools and produces a validated report when available.
- Invalid output/citations, repeated tool requests and missing evidence are handled predictably.
- No recovery action is executed by the agent.
- Provider/capability failures are explicit and never silently fall back to demo.

### Phase 5 — Genuine MCP integration

Implement:

- Independently runnable protected MCP server and all required tools/resources/prompt.
- Copilot SDK client, tool discovery/filtering and guarded callbacks.
- Replace any temporary in-process operational gateway with the real MCP adapter in normal/demo/live runtime.
- Authenticated client/Inspector instructions and transport failure handling.

Acceptance:

- Every MCP acceptance check in Section 10 passes over actual transport.
- An investigation reaches simulator telemetry through MCP.
- Stopping the MCP server visibly breaks the dependency; there is no hidden local bypass.
- A resource read and prompt retrieval are exercised by tests/client examples.

### Phase 6 — Approval, execution, restart and recovery verification

Implement:

- Full state machine, one executable proposal, server-owned policies and operator approval/rejection.
- Separate execution endpoint/service, immutable parameters and stable operation ledger.
- Stale/expired/cancelled proposal handling and remote operation reconciliation.
- Fresh-measurement verification with a clear resolved/escalated outcome.
- UI proposal review and independent approve/execute interactions.

Acceptance:

- Pool and downstream scenarios complete fault → investigation → approval → execution → measured recovery.
- Poison-message cases can correctly escalate without unsafe replay.
- Concurrent/duplicate execution, stale revisions and denied roles are tested.
- A restart and timeout-after-acceptance reuse the same operation ID.
- HTTP success without recovery does not produce `RESOLVED`.

### Phase 7 — Evaluations, model comparison and observability

Implement:

- Forty useful cases with separated labels and frozen replay bundles.
- Semantic/hybrid baselines, fixed-workflow/agent comparison and two-model harness.
- Metric definitions, structured run outputs, manual evidence review export and budget controls.
- Required Micrometer/logging instrumentation and evaluation UI.
- CI deterministic invariants and explicit opt-in live smoke/evaluation paths.

Acceptance:

- The entire dataset is validated for schema, unique meaningful cases and separation from model context.
- Deterministic replay/policy checks pass and are labelled appropriately.
- Live evaluation uses real embeddings/models and the same evidence/corpus when available.
- Reports include failures, dataset/config versions, sample counts and missing usage/cost values honestly.
- Real-model checks not run are listed as blocked, with exact commands needed later.

### Phase 8 — Finish, reproduce and prepare for interviews

Implement:

- Complete UI, documentation, scripts, IntelliJ workflows and example requests.
- Startup diagnostics, model preparation, troubleshooting and bounded cleanup.
- Five-minute demonstration, learning guide, interview story and deployment plan.
- Repository hygiene, appropriate CI and final requirements-to-code/test traceability.

Acceptance:

- `./mvnw verify` succeeds in an environment with required prerequisites.
- Documented demo startup/smoke/scenario commands run against the final code.
- Re-running setup preserves configuration/data and remains idempotent.
- A restart preserves evidence, reports, workflow state and operation identity.
- Core features have working implementations; mandatory paths contain no placeholder returns or unimplemented TODOs.
- No real secret, generated dependency directory, local model file or unsanitized runtime payload is committed.
- Documentation describes the final implementation, including any justified deviations.
- Final status distinguishes implementation completion, deterministic integration validation and actual live-model/quality validation.

## 19. Definition of done and final handover

Track the following checklist in `PROJECT_PROGRESS.md` and include code/test references where useful:

- [ ] Stable compatible Java/Spring/Maven/container versions are pinned and documented.
- [ ] All three applications start independently and together through Compose.
- [ ] IntelliJ can run/debug the Java applications with Docker-hosted infrastructure.
- [ ] Real Kafka alerts and manual intake create durable investigations idempotently.
- [ ] The three required incident families produce real observable behaviour.
- [ ] Real embeddings and scoped hybrid pgvector retrieval are implemented.
- [ ] Documents/chunks/citations have durable versioned provenance.
- [ ] A native tool-calling agent runs under explicit persisted budgets.
- [ ] MCP client/server tools, resources and prompt work over actual transport.
- [ ] Typed reports distinguish observations, hypotheses and unknowns.
- [ ] The agent has no recovery/approval authority.
- [ ] Operator approval binds to immutable action parameters and expires.
- [ ] The deterministic executor reconciles retries with one stable logical operation.
- [ ] Fresh measurements determine resolved versus escalated outcomes.
- [ ] Restarts, duplicates, denied access and invalid output are covered by meaningful tests.
- [ ] Forty held-out cases and separated labels support honest evaluation.
- [ ] Two real model configurations can be compared using the same evidence and corpus.
- [ ] Demonstration mode, replay evidence and live calls are visibly differentiated.
- [ ] Logs, metrics and usage/cost reporting avoid fabricated or misleading values.
- [ ] All required scripts, docs and CI correspond to actual code paths.
- [ ] No external publication, cloud provisioning or unintended data deletion occurred.

### Final Codex handover format

At completion, report:

1. What was implemented, with a concise architecture summary.
2. Exact local startup and IntelliJ run/debug instructions.
3. The shortest path to a complete demo.
4. Tests/checks actually run and their outcomes.
5. Real provider/model/embedding checks actually run, separately from scripted tests.
6. Evaluation results and conditions, or precise reasons they remain unrun.
7. Known limitations and any spec deviations, with rationale.
8. Remaining user-provided configuration, expressed as variable names without exposing secret values.

Use explicit status such as `IMPLEMENTED_AND_VERIFIED`, `IMPLEMENTED_LIVE_CHECK_NOT_RUN` or `INCOMPLETE`. Passing demo checks does not close an outstanding real-model validation item. The project can be fully implemented while a credential-dependent check remains unverified; state both facts accurately.

## 20. Optional extensions after the core is complete

Choose extensions only after observing a need and measuring the existing implementation:

- A learned reranker and query-rewrite experiment.
- A third real provider adapter.
- UI streaming or LLM token streaming with correct cancellation handling.
- Source-code/deployment-diff inspection through an additional read-only tool.
- Reviewed post-incident summary publication.
- Additional service scopes with properly tested tenant/authorization boundaries.
- A more advanced durable runtime if the explicit workflow grows beyond what the current implementation can reasonably maintain.
- A specialist multi-agent comparison with the same evaluation cases, clear responsibilities and measured benefits/costs.
- Actual AWS infrastructure/deployment only after a separate instruction authorizes it.

Do not let optional work delay a working, evaluated core demonstration.

## 21. Official reference starting points

The architecture and acceptance criteria above are project requirements. The following primary sources support the underlying technology concepts. Documentation was consulted on 24 November 2026; Codex must use pages matching the dependency/protocol versions it actually selects.

- [Spring AI getting started and compatibility](https://docs.spring.io/spring-ai/reference/getting-started.html)
- [Spring AI API overview](https://docs.spring.io/spring-ai/reference/api/)
- [Spring AI tool calling](https://docs.spring.io/spring-ai/reference/api/tools.html)
- [Spring AI retrieval augmented generation](https://docs.spring.io/spring-ai/reference/api/retrieval-augmented-generation.html)
- [Spring AI pgvector integration and dimensionality considerations](https://docs.spring.io/spring-ai/reference/api/vectordbs/pgvector.html)
- [Spring AI MCP overview](https://docs.spring.io/spring-ai/reference/api/mcp/mcp-overview.html)
- [Spring AI MCP server starters and security](https://docs.spring.io/spring-ai/reference/api/mcp/mcp-server-boot-starter-docs.html)
- [Spring AI MCP client starters](https://docs.spring.io/spring-ai/reference/api/mcp/mcp-client-boot-starter-docs.html)
- [Spring AI Ollama chat integration](https://docs.spring.io/spring-ai/reference/api/chat/ollama-chat.html)
- [Spring AI Ollama embeddings](https://docs.spring.io/spring-ai/reference/api/embeddings/ollama-embeddings.html)
- [MCP architecture and protocol roles](https://modelcontextprotocol.io/docs/learn/architecture)
- [pgvector official repository/documentation](https://github.com/pgvector/pgvector)
- [Spring Kafka transactions and their boundaries](https://docs.spring.io/spring-kafka/reference/kafka/transactions.html)
- [Anthropic: workflows versus agents and simple composable patterns](https://www.anthropic.com/research/building-effective-agents)

For provider-specific model identifiers, capability flags, API authentication and usage fields, consult the provider's current official documentation during implementation. Record a successful smoke check rather than assuming that an illustrative model name is supported.
