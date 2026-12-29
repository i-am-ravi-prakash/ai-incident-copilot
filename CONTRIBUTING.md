# Contributing

Start with the [demo](README.md#quick-start) and [development setup](docs/development/SETUP.md). Use Java 21 and the Maven Wrapper. The [project specification](docs/development/AI_Incident_Copilot_Codex_Project_Spec.md) describes the scope and acceptance criteria. Current paths and commands live in the README.

## Before submitting a change

1. Add a regression test for changed behavior. For worker changes, cover a retry or a lost lease. For tools, cover out-of-scope requests and unavailable evidence.
2. Run `python3 scripts/validate-evaluation.py` and `./mvnw verify` with Docker running. Report any skipped checks.
3. If the demo changes, run the relevant [scenarios](docs/DEMO.md). Document any live model checks separately with their configuration and limitations.
4. Update the relevant design document and explain the trade-off in the pull request.

Keep credentials, local replay output and model weights out of commits. Keep ground-truth labels outside model inputs.
