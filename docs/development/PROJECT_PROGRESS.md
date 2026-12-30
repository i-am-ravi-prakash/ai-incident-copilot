# Project progress

## Hybrid gateway · 2026-12-29

Feature branch feature/context-gateway started from ae28647. The independent incident-context-gateway checkout owns provider integration, alert delivery and evidence tools. Digital Wallet was read only via Git. Existing services and data volumes were left intact.

- Phases 0–4. Inspected registry, MCP and Kafka contracts. Extracted webhook parsing and published a scoped AlertRaised v1 envelope via a PostgreSQL outbox. Added binding checks, event lookup and startup discovery. The gateway has no Copilot build dependency.
- Phases 5–9. Added per-scope log files, optional PostgreSQL statistics, offline source snapshots, provider limits, audit, MCP authentication and redaction. Moved Loki, Datadog and GitHub adapters to the gateway. An initial offline compile caught an outdated Java package on the extracted webhook. Fixed the package and recompiled.
- Phases 10–11. Integrated two builds with separate databases. Test settings were `export COMPOSE_PROJECT_NAME=context_e2e COPILOT_PORT=28180 OPS_PORT=28181 KAFKA_PORT=29193 POSTGRES_PORT=25532 OPS_MCP_URL=http://127.0.0.1:28181` and GATEWAY_DIR pointed to the local gateway checkout. Ran `./scripts/dev-up.sh --mode demo && ./scripts/demo.sh`. The console check initially found stale provider fields, then a race when an unrelated investigation arrived. Updated the templates to display revision and the check to select both completed example scopes. `python3 scripts/check-console.py` passed.
- Prepared a local replay via `python3 "$GATEWAY_DIR/examples/wallet-replay.py" "$WALLET_DIR" .local/gateway-test`, exported SERVICE_REGISTRY from the generated registry.json and GATEWAY_EVIDENCE_DIR from the generated evidence directory, and restarted the demo. Corrected the generator to select the reconciliation call on line 68. `python3 "$GATEWAY_DIR/examples/check-wallet.py" .local/gateway-test` passed with synthetic logs, redaction and citations against committed wallet source. No actual bank fault or wallet database access.
- Phase 12. `./scripts/evaluate.sh --mode demo --max-cases 40` succeeded, all 40 scripted dispositions matched (20261229T105434850509Z). With `docker compose stop kafka`, `python3 "$GATEWAY_DIR/examples/duplicate-burst.py"` returned one event for 32 deliveries across 8 threads. One pending outbox entry was observed. After `docker compose start kafka`, one published entry and one completed investigation were observed.
- Ran `./mvnw -B -ntp clean verify` in each repository. Exporting OPS_MCP_URL initially caused the web tests to contact a stopped service. Replaced discovery in tests with a test-only bean. Final gateway suite passed 12 tests. Copilot passed 10 unit tests and 5 integration tests. No skips.
- Phase 13. Updated architecture, setup, API, tool and deployment notes. `python3 scripts/validate-evaluation.py`, `python3 -m py_compile scripts/*.py`, shell syntax checks and `docker compose -f compose.yaml -f compose.tracing.yaml config --quiet` passed. Tracing was not exercised. Hosted providers require an authorized service and provider credentials. GitHub Actions needs access to the independent gateway repository before remote integration checks can run.
- Live verification. With the example registry, `export OLLAMA_MODELS="$PWD/../native-models" OLLAMA_PORT=21435` and `./scripts/mac-live.sh` used local Qwen 2.5 1.5B and Nomic over Kafka and MCP. Run d65d2264-9785-467f-8a67-3bd0a806ded1 cited the correct log but misidentified the null object in its summary and produced no hypothesis. Added a post-validation guard for absent, uncited or solely contradicted hypotheses to both worker and replay. Ran `./scripts/mac-stop.sh && ./mvnw -B -ntp clean verify && ./scripts/mac-live.sh`. All 16 Copilot tests passed with no skips. The new live run 1a9ed01b-b0be-49d9-9891-99d168ac42fc passed smoke with two turns, four tool calls and three evidence items. It retained the cited observation and escalated with INSUFFICIENT_EVIDENCE. This was real inference on synthetic catalog evidence. The guard checks structure and attribution, not semantic truth.

## Interview overview

Reworked the README around an investigation diagram, a catalog example and design decisions. Moved launch, replay and upgrade instructions to the development guide. Checked tracked Markdown links and section anchors with Python and ran `git diff --check`. Documentation changes only.

- Final integration on the verified images. Recreated the example with `python3 "$GATEWAY_DIR/examples/wallet-replay.py" "$WALLET_DIR" .local/gateway-final`. After `./scripts/mac-stop.sh`, used the generated registry and evidence mount with COMPOSE_FILE=compose.yaml:compose.mac.yaml in demo mode. Ran `docker compose up -d --no-build --wait --wait-timeout 180`, waited for readiness, then `./scripts/demo.sh && python3 scripts/check-console.py && python3 "$GATEWAY_DIR/examples/check-wallet.py" .local/gateway-final && ./scripts/evaluate.sh --mode demo --max-cases 40`. All passed including wallet replay 74a9bce7-9c49-41ee-b41a-69936501101a and 40/40 disposition matches with no failures or action violations (20261229T110459429164Z). Ran `./scripts/dev-down.sh` and verified `docker compose ps -q` was empty. Volumes retained. Next step for external validation is to onboard a permitted staging scope and compare one known alert with its provider records.

## Repository cleanup · 2026-12-29

Removed 103 obsolete data and documentation files, refreshed the specification and aligned test examples with the current services. Kept applied Flyway migrations unchanged for checksum compatibility.

- `./mvnw -B -ntp clean verify` passed 22 tests with zero failures, errors or skips. The suite initialized a fresh database and upgraded a separate V7 schema with an existing inbox event. The upgraded schema retained the event and accepted a second source and a new service scope.
- `python3 scripts/validate-evaluation.py` passed for 40 active cases and 40 separate labels. `docker compose config --quiet` passed.
- `git diff HEAD --exit-code -- incident-copilot-app/src/main/resources/db/migration` confirmed unchanged migration scripts. A scan of tracked Markdown files found no missing relative file targets. No runtime code or existing database volumes were modified.

## Generic investigations · 2026-12-28

The current implementation is read-only. No cloud resources, external deployments or changes to monitored projects were made.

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
| 9–10 | Updated the console and verified the read-only workflow with independent service scopes. `docker compose config --quiet` passed. Docker Desktop was paused initially. After user resumed it, `./scripts/dev-up.sh --mode demo && ./scripts/demo.sh` and `python3 scripts/check-console.py` passed for catalog and notifications. |
| 11 | Added scoped seeds and replay cases and updated operating and interview guides. `python3 scripts/validate-evaluation.py` validated 40 cases and 40 labels. `./scripts/evaluate.sh --mode demo --max-cases 40` completed 40 scripted outcomes, zero failures and zero action policy violations (20261228T153846802082Z). |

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

## 2026-12-30 — Optional scoped metrics and local constrained reports

The gateway advertises metrics only on registered scopes that enable them. Copilot passes the frozen binding and time window to ops_service_metrics. Local 4096-token Ollama runs with metrics available can switch from tool calling to a separate schema-constrained report after evidence enrichment. The schema limits UUID choices to the evidence supplied in that turn. The existing source, log, disposition and cited-hypothesis validators still apply.

The isolated integration used the following shell settings. APP below denotes the instrumented service repository and GATEWAY_DIR points to the local gateway checkout.

```bash
export COMPOSE_PROJECT_NAME=wallettriage COPILOT_PORT=28180 OPS_PORT=28181 KAFKA_PORT=29193 POSTGRES_PORT=25532
export OPS_MCP_URL=http://127.0.0.1:28181 TELEMETRY_NETWORK=walletobs_telemetry PROMETHEUS_URL=http://prometheus:9090
export GATEWAY_EVIDENCE_DIR="$APP/.local/obs-test"
export SERVICE_REGISTRY=$(OBS_DIR="$GATEWAY_EVIDENCE_DIR" "$APP/scripts/context-snapshot.sh")
export COMPOSE_FILE=compose.yaml:compose.mac.yaml:compose.telemetry.yaml
export OLLAMA_MODELS="$PWD/../native-models" OLLAMA_PORT=21435
./scripts/dev-up.sh --mode demo
```

- `./mvnw -B -ntp clean verify` passed 16 tests initially and 17 after adding the per-run schema test. Gateway verification passed 14 tests. The workflow now references gateway commit f7851d6. Publish the gateway before pushing this workflow.
- With the isolated monitoring stack running, `python3 scripts/check-telemetry.py` in the instrumented application generated a real timeout alert. Grafana delivered it to the gateway and Kafka delivered it to Copilot. Scripted run 5d8cd521-39a3-443f-aa93-24b17e110ea6 reached ANALYSIS_COMPLETE with zero model turns and six tool calls. The audit showed successful log, code search, code read, service metrics and change-history calls. Snapshot history was unavailable.
- To limit memory pressure, stopped the isolated workload and Grafana, retained Prometheus and the read-only log/source snapshot, then ran `./scripts/mac-live.sh`. Submitted a follow-up to `POST /api/v1/incidents/834a265a-f0ad-46c4-87da-4a0844c68eee/investigations` with the operator token and a new idempotency key. The first Qwen 2.5 1.5B run 267fd33e-e807-44d4-946f-1e23725ef9e7 escalated after invalid report or citations.
- Rebuilt the app with `./mvnw -B -ntp package -DskipTests` and `docker compose up -d --no-deps --build incident-copilot-app` under the same live configuration. Repeated the follow-up. Run 098d949b-de01-48dd-8ac6-9006b1ae5d5c reached ANALYSIS_COMPLETE in 86 seconds. Ollama made two successful chat calls. Four MCP calls captured log, code search, code read and metrics evidence. The report cited the log and source and left the underlying cause unknown. This is one successful local follow-up, not a general accuracy claim. `./scripts/mac-stop.sh` stopped this isolated stack and its native model.
- Remaining external check requires authorized Datadog credentials and a scoped hosted log sample. No hosted telemetry was sent.
