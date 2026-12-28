# Project progress

## Generic investigations · 2026-12-28

The current implementation is read-only. Historical entries below describe the previous application. No cloud resources, external deployments or changes to monitored projects were made.

| Phase | Changes and acceptance checks |
| --- | --- |
| 0 | Ran `git status -sb`, `git fetch origin master`, `git switch -c feature/generic-investigations origin/master`, `java -version`. Clean starting tree matched upstream c4d22c6, JDK 21.0.11. |
| 1 | Added the service registry and incident mapping. Flyway V8 retains prior audit data and escalates legacy unfinished work. `./mvnw -o -B -ntp -DskipTests compile` passed. |
| 2 | Manual, Kafka, generic, Grafana and Datadog inputs use scoped event identities. `./mvnw -o -B -ntp -pl incident-copilot-app -am test -Dtest=AlertHooksTest -Dsurefire.failIfNoSpecifiedTests=false` passed 2 tests. |
| 3 | Added bounded Loki and Datadog queries with scope checks. `./mvnw -o -B -ntp -pl ops-mcp-server -am test -Dtest=LogReaderTest -Dsurefire.failIfNoSpecifiedTests=false` passed after replacing a stalled Mockito attachment with a stub. Additional Datadog coverage passed in final verification. |
| 4 | Pinned GitHub source path lookup, blob reads and patch excerpts. `./mvnw -o -B -ntp -pl ops-mcp-server -am test -Dtest=SourceReaderTest -Dsurefire.failIfNoSpecifiedTests=false` passed with stubbed responses. |
| 5 | Replaced the operations surface with narrow MCP tools. `./mvnw -o -B -ntp -pl ops-mcp-server -am test` passed 4 tests at this stage, including authenticated SDK transport. |
| 6–7 | Bounded agent dispatch and service/environment filtering for both retrieval branches. `./mvnw -o -B -ntp -DskipTests compile` passed. |
| 8 | Evidence-backed observations, unknowns and advisory next steps. `./mvnw -o -B -ntp -pl incident-copilot-app -am test -Dtest=ScriptedInvestigatorTest,AlertHooksTest -Dsurefire.failIfNoSpecifiedTests=false` passed 4 tests. |
| 9–10 | Updated the console, removed the simulator module, runtime credentials, Compose dependencies, fault scripts and all remediation operations. `docker compose config --quiet` passed. Docker Desktop was paused initially. After user resumed it, `./scripts/dev-up.sh --mode demo && ./scripts/demo.sh` and `python3 scripts/check-console.py` passed for catalog and notifications. |
| 11 | Replaced active seeds and replay cases, archived old examples and updated operating and interview guides. `python3 scripts/validate-evaluation.py` validated 40 cases and 40 labels. `./scripts/evaluate.sh --mode demo --max-cases 40` completed 40 scripted outcomes, zero failures and zero action policy violations (20261228T153846802082Z). |

### Reproduction and validation

Isolated Compose settings used for local checks from the project root

```bash
export COMPOSE_PROJECT_NAME=copilot_generic COPILOT_PORT=28080 OPS_PORT=28081 KAFKA_PORT=29093 POSTGRES_PORT=25432 OPS_MCP_URL=http://127.0.0.1:28081
export OLLAMA_MODELS="$PWD/../native-models" OLLAMA_PORT=21435
```

- Ran `./scripts/mac-live.sh` twice with native Ollama, Qwen 2.5 1.5B and Nomic 768-dimensional embeddings on fixture inputs. The first investigation e1dd9b7f-836c-4fab-8cc3-daa92924c39b repeated log calls without reading code. Added a bounded stack-frame lookup and required a source excerpt in live smoke. The second investigation d37c7bee-76ba-4750-869e-729c3ccf562c passed smoke with 4 turns, 4 evidence items and a cited null-pointer observation. Its disposition was INSUFFICIENT_EVIDENCE and state ESCALATED. The underlying cause of the null item was unproven. Ran `./scripts/mac-stop.sh`. Final redaction and Datadog scope edits were verified in the subsequent Java and demo checks.
- `./mvnw -B -ntp clean verify` passed before and after the frame change. Final run passed 5 MCP tests, 12 app tests and 4 PostgreSQL/Kafka integration tests, zero failures or skips.
- `for file in scripts/*.sh; do bash -n "$file" || exit; done`, `python3 -m py_compile scripts/*.py`, `docker compose -f compose.yaml -f compose.mac.yaml config --quiet` and `docker compose -f compose.yaml -f compose.tracing.yaml config --quiet` passed. The tracing overlay was configuration-checked only.
- Final `./scripts/dev-up.sh --mode demo && ./scripts/demo.sh && python3 scripts/check-console.py && ./scripts/evaluate.sh --mode demo --max-cases 40` passed. Datadog and generic replay, conflicts and unknown scopes, Grafana isolation, manual intake and authenticated pages passed. Run 20261228T155047450166Z matched 40/40 expected dispositions (20 complete, 20 insufficient). This measures scripted behavior only. Ran `./scripts/dev-down.sh && docker compose ps -q` successfully with no remaining running containers in the isolated stack. Volumes retained.
- Next validation requires an authorized real service mapping, its deployed GitHub SHA and log credentials. Send a known alert and compare the report to the actual log window and pinned source. Real provider tenants, hosted chat and an upgrade with existing production data have not been exercised.

## Historical implementation log

## Previous checkpoint · 2026-11-26

**Local demo implemented and exercised.** The latest reactor verification passed 16 tests, including five PostgreSQL/Kafka Testcontainers tests. Compose startup, smoke, all three fault scenarios, scripted replay, and restart persistence were exercised on macOS arm64. The current stack uses Java 21, PostgreSQL/pgvector, Kafka KRaft and SDK Streamable HTTP. Tests and corrections are logged below.

| Phase | Acceptance status |
| --- | --- |
| 0 | Stable reactor, Java 21 wrapper, and SDK handshake verified. Demo startup works with no application provider credentials. |
| 1 | Fresh migrations, manual and Kafka intake deduplication, outbox, stateless viewer restrictions, and browser login verified. Individual DLT offsets and admission timing are not separately tested in the container suite. |
| 2 | Pool exhaustion and gateway faults caused observed errors and supported measured recovery. The poison scenario produced a dead-letter observation and escalated. |
| 3 | Seed ingestion, version replacement, idempotent jobs, old source resolution and vector SQL were exercised. Demo plan comparison completed. Live embeddings, failed publication under an injected provider outage, and large-corpus retrieval performance remain open. |
| 4 | Bounded scripted investigation and scoped reports verified. Native Ollama/OpenAI adapters compile, including tool registration and application-owned dispatch. Live provider capability, exact native conversation reconstruction after restart and live report validation remain open. |
| 5 | Protected SDK connectivity, discovery, resource/prompt access, simulator-backed evidence and disconnected-source behavior verified. The operational schemas use the fixed local group/topic and a shared date/scope/limit envelope. |
| 6 | Separate approval/execution, stale revision, expiry, concurrent execution, timeout-after-acceptance and three-sample verification exercised. Restart persistence was checked after completed operations. A process kill during the simulator's application window remains untested. |
| 7 | All 40 fixture policy cases and a five-case database-backed replay evaluated. Live two-model comparison, provider cost and claim entailment remain open. |
| 8 | Compose instructions, IntelliJ run/debug instructions, OpenAPI, console, tests, CI configuration, learning guide and local/future deployment documentation delivered. CI workflow has not run remotely. |

### Definition of done

- [x] Stable Java/Spring/Maven/container choices pinned and documented.
- [x] All three applications started independently and via Compose.
- [x] IntelliJ run/debug configuration documented and equivalent host JVM startup exercised with Docker infrastructure.
- [x] Kafka alerts and manual intake create durable deduplicated investigations.
- [x] Three simulator fault families produced measured observations.
- [ ] Live embeddings configured in code. Actual live dimensions and semantic quality are unmeasured.
- [x] Versioned documents, chunks and captured citations persist.
- [x] Investigation runtime enforces persisted budgets, fences and a separate privileged recovery path.
- [x] MCP tools, resources and prompt use real transport.
- [x] Reports separate observations, hypotheses and unknowns.
- [x] Models receive read-only tool definitions and no approval or executor authority.
- [x] Operator approval binds to version/hash and expires.
- [x] Stable operation ID reconciles duplicate execution and timeout after remote acceptance.
- [x] Fresh samples govern resolution or escalation.
- [x] Restart preservation, duplicates, denied access and invalid citations have tests or runtime checks.
- [x] Forty distinct case bundles with separately held ground truth.
- [ ] Two real chat configurations implemented. Same-corpus live comparison awaits configured providers.
- [x] Demo, replay and live configuration are explicitly distinguished.
- [ ] Structured logs and queue/state metrics implemented. Full prescribed latency, token, failure and audit metric coverage remains partial.
- [x] Runnable local scripts, documentation and CI definition added.
- [x] Work remained local. The original sample and existing files were preserved.

**Next concrete live step** — With a reachable Ollama runtime, run `./scripts/prepare-models.sh`, set `OLLAMA_EMBEDDING_MODEL` and `EMBEDDING_MODEL_DIGEST`, then start `./scripts/dev-up.sh --mode live --provider ollama`, seed with `python3 scripts/seed-knowledge.py`, and run `./scripts/smoke.sh --mode live`. To compare both configured real models, supply an application-owned `OPENAI_API_KEY`, copy the example registry to `evaluation/model-configs.local.json`, and run `./scripts/evaluate.sh --mode live --models evaluation/model-configs.local.json --max-cases 5 --max-total-tokens 30000`. The optional Compose Ollama profile was syntax-checked. No model was downloaded or called.

## 2026-11-26 · Phase 0 in progress

- Read the complete brief. No root or ancestor `AGENTS.md` found. Added root instructions. `git status --short --branch` exited 128 because the directory has no Git metadata. The original sample Java source and IntelliJ files were preserved.
- `java -version`, `mvn -v`, `uname -m`, `docker compose version`, and `/usr/libexec/java_home -V` succeeded. Host is macOS arm64 with Homebrew Java 21.0.11, Maven 3.9.11, Docker client 29.9.3 and Compose 5.7.1. `docker version` exited 1 because the desktop socket does not exist. The app, database, Kafka and Ollama default ports were absent from the `lsof` listener inventory.
- `command -v ollama` found no executable. An `OPENAI_API_KEY` environment variable name is present. Its value, provenance, and usability were not inspected. No live provider calls have been made.
- Direct `curl` to Maven Central failed with DNS error 6 under the sandbox. Escalated `curl -fsSI --max-time 10 https://repo.maven.apache.org/maven2/org/springframework/ai/spring-ai-bom/1.1.8/spring-ai-bom-1.1.8.pom` exited 0 with HTTP 200.
- Added the four-module reactor and three independent Spring Boot entry points. Stable version selection and provider isolation strategy are in `docs/TECH_STACK.md`.

Next: generate the pinned wrapper, compile, inspect the resolved tree and run an SDK transport smoke test before starting Phase 1. Phases 1–8 remain incomplete.

### Phase 0 checks

- `mvn -N org.apache.maven.plugins:maven-wrapper-plugin:3.3.4:wrapper -Dmaven=3.9.11 -Dtype=only-script` exited 0.
- `./mvnw -B -ntp test dependency:tree` exited 0 before the MCP test was added. The resolved stable dependency versions are recorded in TECH_STACK.
- `./mvnw -o -B -ntp test` initially exited 1 because the sandbox denied the embedded server's socket bind. The escalated `./mvnw -o -B -ntp test dependency:tree` exited 0 with one passing test. `McpTransportTest` negotiated protocol 2025-11-25, listed tools and called a test-only echo tool over Streamable HTTP.
- `open -a Docker` exited 1 because Launch Services could not find Docker by name. Phase 1 infrastructure checks remain pending.

Phase 0 reactor and MCP checks passed. Next: Phase 1 persistence, intake, and role checks. The full demo and provider startup checks remain pending.

## 2026-11-26 · Phase 1 in progress

- Added pinned PostgreSQL/pgvector and Kafka Compose infrastructure, separate database roles, idempotent local secret setup, and infrastructure start/stop scripts.
- Implemented Flyway intake migration, bearer-only API roles, UI form login and read views, request validation, idempotent REST and Kafka intake, bounded alert DLT handling, acknowledged lifecycle outbox relay, and a fenced database claim for an explicitly labelled smoke worker.
- `./mvnw -B -ntp test` exited 0 after Phase 1 code compiled. At that point the sole executed test was the Phase 0 MCP transport smoke. Added `IntakeSecurityTest` afterward.
- `docker compose config --quiet` with temporary inline placeholder variables returned without diagnostics. `./scripts/infra-up.sh` exited 1 before creating configuration because Docker's daemon socket does not exist. Both `open /Applications/Docker.app` and `open '/Applications/Docker.app/Contents/MacOS/Docker Desktop.app'` exited 1 with macOS error -10827, missing executable.
- Escalated `./mvnw -o -B -ntp verify` exited 1 during packaging due to uncached Spring Boot buildpack and loader dependencies. Retried without offline mode.

Incomplete Phase 1 gates: actual migrations/restarts, concurrent and duplicate intake, Kafka DLT and outbox integration, role tests pending confirmation, and queue-response timing. The worker is a no-model smoke task. No live checks have been performed. Phases 2–8 remain incomplete.
- Escalated `./mvnw -B -ntp verify` exited 0. It built all artifacts and ran 3 tests (MCP transport plus 2 API security tests), with no failures or skips. It did not execute database or Kafka integration tests.
- Phase 1 role acceptance is verified for API viewer access and forbidden writes. Operator create, UI session/CSRF, full startup, migrations, Kafka and restart acceptance remain outstanding. Continuing independent Phase 2 implementation.

## 2026-11-26 · Phase 2 in progress

- Added shared payment and alert contracts, the simulator Flyway migration, bounded Kafka load, payment processing and deduplication, separate control/payment pools, downstream and poison faults, telemetry, committed-offset lag, and a revision-bound desired-state operation ledger.
- `./mvnw -o -B -ntp -pl payment-simulator -am test` exited 0 on initial compile; no test existed at that point. Added a hash-binding test and scenario invocation script and reran.
- Runtime acceptance for all scenarios, telemetry during exhaustion, recovery and restart is blocked by the missing Docker daemon. The retry and throughput outcomes have not been measured. Bounded durable telemetry retention and broader integration tests are still pending.
- `bash -n scripts/simulator-scenario.sh` and `./mvnw -o -B -ntp -pl payment-simulator -am test` exited 0. The operation hash test passed; it covers binding of operation ID, revision and action.

## 2026-11-26 · Phase 3 in progress

- Added asynchronous fenced ingestion, immutable versions, section-aware source offsets, pgvector cosine and PostgreSQL lexical search with reciprocal rank fusion, source resolution, an isolated deterministic embedding collection, an Ollama Spring AI embedding adapter, 21 reviewed seeds and one retired example outside the seed allowlist.
- `./mvnw -o -B -ntp -pl incident-copilot-app test` initially exited 1 because the sandbox blocked Mockito dynamic attachment. Selected the subclass mock maker. Escalated `./mvnw -o -B -ntp verify` then exited 0 with six tests, including Unicode offset integrity and deterministic embedding isolation.
- PostgreSQL retrieval and re-index behavior remain unverified; no Ollama endpoint was available to measure the live vector dimension. HNSW, retrieval comparison and full ingestion idempotency-key contract remain outstanding. Continuing independent Phase 4 work.

## 2026-11-26 · Phase 4 in progress

- Added a leased investigation worker, persisted model/tool budgets and steps, captured evidence, immutable typed reports, citation checks, cancellation and read APIs. Demo reasoning is scripted from returned evidence. Both Spring AI chat adapters disable automatic tool execution and are selected by named configuration.
- `./mvnw -o -B -ntp -pl incident-copilot-app test` exited 0 with six tests. The scripted report tests exercise consistent evidence, conflicting evidence, citation scope and injected text.
- No full database-backed investigation or real chat capability check ran. Persisted steps and cached reads survive restart, but reconstruction of the native chat conversation is outstanding. Phase 6 owns approval and execution; an action recommendation at this checkpoint does not create an executable proposal.

## 2026-11-26 · Phase 5 in progress

- Replaced the temporary direct telemetry path with an SDK Streamable HTTP client. Added dedicated MCP bearer authentication, host/origin checks, six scoped telemetry tools, two resources and a prompt on the standalone server.
- Escalated `./mvnw -o -B -ntp verify` exited 0 with eight tests. MCP tests negotiated the protocol, exercised a test-only tool, rejected invalid scope and read the actual resource and prompt. Real simulator-backed telemetry and a complete database-backed investigation over MCP remain unverified.

## 2026-11-26 · Phase 6 in progress

- Added immutable proposals and approvals bound to version/hash, independent execution, a fenced executor ledger using the same remote ID after uncertainty, fresh baseline and three post-action samples, and UI approval/rejection/execution forms. Recommendation eligibility is checked against captured simulator signals.
- `./mvnw -o -B -ntp -pl incident-copilot-app,payment-simulator -am test` exited 0 before the UI edits. Eight tests passed, including a fresh-sample policy test that rejects unchanged lag, recurring timeouts and missing data.
- Database races, expired approvals, timeout-after-acceptance, UI rendering against a deployed app and measured recovery remain unverified. The missing Docker daemon blocks the end-to-end scenarios.
- `./mvnw -o -B -ntp -pl incident-copilot-app -am test` exited 0 after the UI edits, with seven passing tests. UI rendered behavior still requires a running server with a migrated database.

## 2026-11-26 · Phase 7 in progress

- Added 40 distinct frozen replay bundles and separate scoring annotations. `python3 scripts/validate-evaluation.py` exited 0, validating exact case/label pairing, scope, top-level fields and uniqueness.
- Implemented queued replay evaluation with scripted/native strategies, explicit replay metadata, semantic and hybrid candidate baselines, failure records, JSON/Markdown/CSV exports and a claim-review sheet. The runner uses labels only on the scoring side.
- `./mvnw -o -B -ntp -pl incident-copilot-app -am test -Dtest=FrozenReplayPolicyTest -Dsurefire.failIfNoSpecifiedTests=false` exited 0. One deterministic test checked action policy and valid scoped citation IDs across all 40 cases. This was an in-process policy check, with no pgvector retrieval or external model requests.
- Running the full replay benchmark requires PostgreSQL and seed ingestion. Live evaluation and quality measurements remain unrun. The budget controls limit admission; provider requests already in flight may finish after the client deadline.

## 2026-11-26 · Phase 8 in progress

- Added Compose apps, locally built images, environment setup and port mappings, startup/stop and scenario scripts, opt-in model preparation, OpenAPI, a report and action console, a CI workflow, architecture and learning documentation, and a future AWS deployment plan.
- `bash -n scripts/*.sh`, `python3 -m py_compile scripts/*.py`, and `docker compose config --quiet` with temporary inline test values exited 0.
- The initial `./mvnw -B -ntp verify` after introducing Failsafe exited 1. Its unit/transport suites passed, and the two container test methods errored during setup because Docker had no daemon.
- Directly ran `'/Applications/Docker.app/Contents/MacOS/Docker Desktop.app/Contents/MacOS/Docker Desktop'` with approved local permissions. It exited 0 and started Docker. Approved `docker info --format '{{.ServerVersion}}'` returned 29.9.3. The unprivileged sandbox cannot access the Docker socket.
- Retried `./mvnw -B -ntp verify` with Docker access. Retried `./scripts/dev-up.sh --mode demo`. PostgreSQL and Kafka image downloads are in progress. The first integration retry completed all component tests and has reached infrastructure provisioning. Do not treat an in-progress gate as passed.
- `./mvnw -B -ntp verify -DskipITs` exited 0 after follow-up/audit and OpenAPI changes. Additional tests were added afterward and need a final run.

Next: wait for pinned images, inspect the integration and Compose startup outcomes, then run seed, smoke, three fault scenarios, restart and replay checks. Run live checks only with an explicitly configured application provider and reachable live embeddings.

### Runtime checks and corrections

- The first Docker-enabled verify ran against a stale class set because a second local build was started during Testcontainers image downloads. It exited 1 with an InnerClasses mismatch. Serialized host Maven builds from then on.
- `./scripts/infra-up.sh` initially exited 1. The Kafka image's non-root user could not write the mounted log directory. Added a one-shot scoped volume ownership initializer. The retry exited 0 with PostgreSQL and Kafka healthy.
- Approved `./mvnw -B -ntp clean verify` exited 0 with eleven component/transport tests and three Testcontainers tests (manual idempotency, Kafka duplicate/conflict handling and lifecycle publication, and active knowledge version/provenance). A later `./mvnw -B -ntp verify` exited 0 with eleven component/transport tests and four Testcontainers tests, adding unapproved/expired recovery and concurrent logical-operation identity.
- Started the packaged apps as independent Java processes on 18080–18082 with local Compose infrastructure. Seed submission and `./scripts/smoke.sh --mode demo` passed. The initial pool scenario escalated correctly because clock skew put the change 1.6 ms before the incident window. Added a two-second scenario lookback. Retried the same host smoke and pool demo. The pool run entered WAITING_APPROVAL and operation `4acc564d-51b2-4c8a-9f9f-7ff969b8d83d` resolved after fresh samples.
- The following scenario hit HTTP 429 from the bounded simulator load generator while the previous batch was active. The local demo script now retries explicit admission denial for at most 60 seconds. Separate scenarios and replay still need execution on the final stack.
- `docker compose exec -T postgres psql -U postgres -d copilot < scripts/sql/retrieval-plan.sql` exited 0. With 83 active demo chunks, a single query returned six matching neighbors out of six with forced HNSW versus exact. This is one local plan observation with deterministic embeddings.
- The final Compose runtime image switched to a single host Maven build followed by jar-only image assembly. `./scripts/dev-up.sh --mode demo` exited 0. `python3 scripts/seed-knowledge.py` completed all 21 seed ingestions. `./scripts/smoke.sh --mode demo` exited 0 over the real local transports.
- `./scripts/demo.sh --scenario db-pool` and `./scripts/demo.sh --scenario downstream-timeout` exited 0. Operations `d68f13c7-60d0-4c77-a933-89afe236f791` and `1d1501f7-a30b-4de4-8fb3-d5bee8dd9c57` reached RESOLVED using fresh samples. `./scripts/demo.sh --scenario poison-message` exited 0 and escalated its measured invalid event without executing an operation.
- `./scripts/evaluate.sh --mode demo --max-cases 5` exited 0. Output `evaluation/run-output/20261126T075109763380Z` recorded five outcomes, five disposition/action proxy matches, zero failures/violations, and two of five one-label relevance hits for both retrieval baselines. Median local wall time was 18 ms across those five cases. These are deterministic fixture results.
- A local Python HTTP validation signed in via the CSRF-protected operator browser flow, rendered incident, knowledge and replay pages, and fetched the viewer-authenticated OpenAPI document. It exited 0.
- `./scripts/setup.sh` preserved the existing environment file byte-for-byte. `./scripts/dev-down.sh` followed by `./scripts/dev-up.sh --mode demo` preserved the two resolved run and operation IDs, evidence counts and report checksums. Post-restart demo smoke passed.
- `./scripts/prepare-models.sh` exited 1 because no Ollama executable is installed. The environment's preexisting key was not treated as verified application credentials. No hosted provider request, live embedding, model capability run or live benchmark was performed.

### Final local validation

- `./mvnw -B -ntp verify` exited 0 after the final migration, JPA audit and health changes. The later run including the new timeout-after-acceptance test exited 0 with 11 component/transport tests and five Testcontainers tests, zero failures and zero skips. The fixture withheld the first simulator response past its read timeout. Reconciliation queried the same operation ID and advanced to VERIFYING after one POST.
- The final Compose scenario suite passed. The pool operation `19567f64-5e0c-4107-b113-ae4cd9e11d35` and downstream operation `cc719827-4f6a-4ca5-8835-1eb0bb5c02ad` both reached RESOLVED. The poison investigation `cb39a394-0b02-4743-8ef1-d6e0e6b018b6` escalated. Seed and smoke checks passed.
- The later `./scripts/evaluate.sh --mode demo --max-cases 5` exited 0. The ignored output `evaluation/run-output/20261126T075756408362Z` contains five disposition/action proxy matches, zero failures/violations, two one-label relevance hits per retrieval strategy and a 14 ms median across five fixture outcomes. Provider usage and cost were unavailable. These checks do not measure live quality.
- Stopped the local operations container using `docker compose stop ops-mcp-server`. A fresh investigation recorded six failed operational tool steps, no operational evidence and ESCALATED. Overall health returned HTTP 503 while liveness remained UP. `docker compose start ops-mcp-server` restored overall health. The command chain exited 0.
- A local authenticated HTTP check verified final severity/state filtering, repeat knowledge submission and a 409 on key/content conflict. A telemetry credential was refused by the executor API. A valid request with a stale revision returned 409 and produced no remote operation record. The check exited 0.
- `docker compose config --quiet`, `docker compose --profile ollama config --quiet`, `bash -n scripts/*.sh`, `python3 -m py_compile scripts/*.py`, and `python3 scripts/validate-evaluation.py` exited 0. Local model weights and replay output are outside the tracked deliverable.
- With the optional Ollama profile present and default startup discovering the published ports from Compose, `./scripts/dev-down.sh`, `./scripts/dev-up.sh --mode demo`, and `./scripts/smoke.sh --mode demo` all exited 0. The running demo is available at `http://127.0.0.1:8080/ui/incidents`. The generated configuration and database volumes remain available.

### Documentation and repository cleanup

Moved historical records to docs/development, separated personal study notes, removed the IDE starter class and stopped tracking IntelliJ metadata. Added the incident walkthrough and documented the distinction between scripted checks and live validation.

- `python3 scripts/validate-evaluation.py` passed for 40 distinct cases and 40 labels.
- `./mvnw verify` initially stopped at the socket test in a restricted environment. With socket access, Testcontainers could not find a running Docker daemon.
- `./mvnw verify -DskipITs` passed with 11 tests and no skips.
- `git diff --cached --check` passed. A temporary link and XML check validated 41 relative links and the SVG.
- Next step is to run full verification with Docker available. No fresh Compose or model runs were performed for this change.

### Live model gate
- `bash -n scripts/validate-ollama.sh` and `python3 -m py_compile scripts/check-local.py` passed. The new probe distinguishes a valid live observation from a fallback report. Local Ollama image preparation started. Model and retrieval results are pending.

### Retrieval comparison
- Baseline `./mvnw verify` passed with Docker running. Added strict and relaxed comparisons, a lexical baseline and guard tests for explicit search operators. Run `python3 scripts/score-retrieval.py` after seeding.

### Independent recovery policy
- Extracted RecoveryPolicy and Captured so authorizing live proposals no longer constructs a demo report. Invalid capacities and out-of-range revisions fail closed. `git diff --check` passed. Recheck against the 40 frozen cases with the citation tests.

### Citation checks
- Action citations must independently establish the policy decision. Reject repeated references and overlapping support and contradiction. Added a valid-ID counterexample with an unsaturated pool. `git diff --check` passed.
- `python3 scripts/score-retrieval.py` on 40 demo questions returned Recall@6 of 0.325 semantic, 0.425 lexical, 0.325 strict hybrid and 0.400 relaxed hybrid. Live comparison pending.

### Failure injection
- Added simultaneous approval versus rejection and a remote APPLIED response with a mismatched hash. `git diff --check` passed. Run the full Testcontainers suite after stopping the isolated model stack to limit memory use.

### Integration and measurement checkpoint

All Compose validation here used an isolated `COMPOSE_PROJECT_NAME=copilot_review` and alternate host ports for PostgreSQL, Kafka and the three Java applications. Existing application volumes were left alone.

- Pulled `nomic-embed-text:v1.5` and `qwen2.5:1.5b` into the Compose Ollama service. `OLLAMA_CHAT_MODEL=qwen2.5:1.5b ./scripts/validate-ollama.sh` verified the embedding shape and ingested 21 documents but failed during chat model loading. Retrying with `OLLAMA_CONTEXT_SIZE=4096` loaded the model and ended with INVESTIGATION_FAILED. No hosted requests were made.
- `OLLAMA_CHAT_MODEL=qwen2.5:1.5b ./mvnw -pl incident-copilot-app -am -Dtest=OllamaToolProbe -Dsurefire.failIfNoSpecifiedTests=false test` passed in isolation. One native tool request matched the required name and arguments.
- `python3 scripts/score-retrieval.py` measured 18/40 strict versus 17/40 relaxed hits at six on live vectors. After source diversification a new comparison measured 18/40 strict versus 21/40 hybrid. See [evaluation details](../EVALUATION.md).
- `./scripts/tracing-demo.sh` and `python3 scripts/check-observability.py` passed. The authenticated viewer page rendered operational steps. Jaeger returned trace `559e76a72ce345a2c1ec08ba37a69346` with all three services. Trace storage is ephemeral.
- `./mvnw verify` reported 13 component and transport tests and seven integration tests passing. Both the original baseline and the first full feature run logged scheduled work after container shutdown and a fork shutdown timeout. Moved resource cleanup into Spring's context destruction lifecycle for a clean retest.
- Final `./mvnw verify` passed with 20 tests, zero failures or skips and no teardown errors or fork timeout. `python3 scripts/validate-evaluation.py` passed for all 40 cases and labels. `git diff origin/master --check` passed.
- `./scripts/dev-up.sh --mode demo`, `python3 scripts/seed-knowledge.py`, `./scripts/demo.sh --scenario db-pool`, `./scripts/demo.sh --scenario downstream-timeout` and `./scripts/demo.sh --scenario poison-message` passed. Both recoveries verified and the invalid event escalated. `./scripts/evaluate.sh --mode demo --max-cases 5` recorded five outcomes with no failures or policy violations. Stopped the isolated services and retained the local volumes.
- Next step is an end-to-end live retest with more inference capacity. Only the real embedding retrieval comparison and the isolated chat tool-selection probe have passed the live checks.

### Apple Silicon live investigation fix

- The review container's Ollama log showed an HTTP 500 at 120 seconds for the application and a 92-second isolated call. Native Metal moved inference outside Docker's CPU-only resource budget. The Mac override configures one investigation at a time, 256 MiB Java service heaps and a 384 MiB Kafka heap. The local model timeout, tool gate and report checks remain unchanged.
- Homebrew could not recognize the host macOS version. Added a local archive installer with the official 0.13.5 SHA-256 digest. The launcher checks installed tags before pulling. Tests reused the existing Ollama model files copied from the isolated review volume into a workspace directory.
- The first live application run completed with two evidence items. The launcher was edited during that run and the outer shell exited with a syntax error afterward. Rechecked all shell files with Bash and reran the finished launcher from a cold start.
- With alternate ports, `COMPOSE_PROJECT_NAME=copilot_review OLLAMA_MODELS="$PWD/../native-models" ./scripts/mac-live.sh` exited 0. Archive verification, native startup, real embedding probe, 21 document seed requests and live smoke passed. Run `d5d1f106-eb22-4809-ac15-ff37bab121dd` reached ANALYSIS_COMPLETE with two turns and two evidence items. The two chat requests returned HTTP 200 in 22.69 s and 19.67 s. The application did not use demo reasoning.
- `./mvnw verify` passed all 21 tests, including seven integration tests. `docker compose -f compose.yaml -f compose.mac.yaml config --quiet` passed. `COMPOSE_PROJECT_NAME=copilot_review ./scripts/mac-stop.sh` exited 0 and the review port was closed. The existing five default-project containers remained running.
- Next quality check is a live incident replay with separate factual review. The smoke result alone does not validate diagnoses or live remediation.
