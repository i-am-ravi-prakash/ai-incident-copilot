# Development setup

Use Java 21, Docker Compose v2, Bash, curl, OpenSSL and Python 3.9+. Import the root Maven project into IntelliJ and select JDK 21. Run the [quick start](../../README.md#quick-start) from the root terminal. The setup script generates local credentials. Keep .env private. Use a separate Compose project name and unused COPILOT_PORT, OPS_PORT, KAFKA_PORT and POSTGRES_PORT when sharing a host.

Run `./mvnw verify` with Docker available for integration tests. For debugging, start with breakpoints in IncidentIntake, AgentWorker, LogReader and SourceReader. Run the relevant JUnit test in IntelliJ. The original project specification is retained for historical context.

## Apple Silicon with 8 GB

Stop the demo with `./scripts/dev-down.sh`. Close memory-intensive applications. Run `./scripts/mac-live.sh`. The launcher can install native Ollama and download models. It uses Qwen 2.5 1.5B, a 4096-token context and Nomic embeddings. Allow time for JVM startup and model swaps. Inspect .local/ollama.log and Compose logs if readiness fails. Use `./scripts/mac-stop.sh` when finished. Volumes persist.

The built-in examples use synthetic evidence in both modes. A real model can escalate or fail validation. With a custom registry submit an alert using [these instructions](../API.md) and inspect the evidence directly.
