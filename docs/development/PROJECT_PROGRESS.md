# Project progress

## Interview overview

Reworked the README around an investigation diagram, a catalog example and design decisions. Moved launch, replay and upgrade instructions to the development guide. Checked tracked Markdown links and section anchors with Python and ran `git diff --check`. Documentation changes only.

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
