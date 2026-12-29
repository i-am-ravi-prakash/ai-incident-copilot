# Development setup

Use Java 21, Docker Compose v2, Bash, curl, OpenSSL and Python 3.9+. Import the root Maven project into IntelliJ and select JDK 21. The setup script generates local credentials. Keep .env private. Use a separate Compose project name and unused COPILOT_PORT, OPS_PORT, KAFKA_PORT and POSTGRES_PORT when sharing a host.

## Quick start

Start Docker Desktop, then run from the repository root.

```bash
./scripts/dev-up.sh --mode demo
./scripts/demo.sh
python3 scripts/check-console.py
```

Open [the incident console](http://127.0.0.1:8080/ui/incidents) or use the address printed by the launcher. Sign in as `operator` or `viewer` using the corresponding `UI_OPERATOR_PASSWORD` or `UI_VIEWER_PASSWORD` from the generated private `.env`. The demo script indexes four documents and submits manual, generic and Datadog catalog alerts plus a Grafana webhook for notifications. Select an investigation to inspect the captured source lines and logs. Use `./scripts/dev-down.sh` to stop this project without deleting its volumes.

The default registry serves **synthetic replay evidence** for two independent service scopes. Demo mode uses scripted checks and deterministic embeddings. Live mode uses a real model and embeddings. Switching models does not turn fixtures into provider data.

## Local validation

```bash
./mvnw verify
python3 scripts/validate-evaluation.py
./scripts/evaluate.sh --mode demo --max-cases 40
```

Keep Docker running for integration tests and the demo stack running for replay. For debugging, start with breakpoints in IncidentIntake, AgentWorker, LogReader and SourceReader. Run the relevant JUnit test in IntelliJ.

## Apple Silicon with 8 GB

Stop the demo with `./scripts/dev-down.sh`. Close memory-intensive applications. Run `./scripts/mac-live.sh`. The launcher can install native Ollama and download models. It uses Qwen 2.5 1.5B, a 4096-token context and Nomic embeddings. Allow time for JVM startup and model swaps. Inspect .local/ollama.log and Compose logs if readiness fails. Use `./scripts/mac-stop.sh` when finished. Volumes persist.

The built-in examples use synthetic evidence in both modes. A real model can escalate or fail validation. With a custom registry submit an alert using [these instructions](../API.md) and inspect the evidence directly.

## Upgrading an existing installation

Stop old workers first. Flyway V8 preserves completed reports and historical records, and marks legacy in-flight work escalated for manual review. Old incidents have no trustworthy repository mapping. Re-submit them against a registered scope. Keep existing volumes and database credentials. Leave versioned SQL migrations unchanged so Flyway can validate previously applied checksums.
