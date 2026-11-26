# AI Incident Investigation and Recovery Copilot

A Java 21 application for investigating synthetic payment failures. Kafka supplies the payment and alert streams. PostgreSQL stores incidents, evidence and approved operations. The copilot reads telemetry through an MCP server and retrieves reviewed knowledge with pgvector plus full-text search. A separate executor handles operator-approved simulator recovery.

See [the architecture](docs/ARCHITECTURE.md), [the implementation brief](AI_Incident_Copilot_Codex_Project_Spec.md) and [the validation checkpoint](PROJECT_PROGRESS.md).

## Start locally

Prerequisites are Java 21, Docker with Compose, Python 3 and OpenSSL. The Maven Wrapper supplies Maven 3.9.11.

```bash
./scripts/dev-up.sh --mode demo
python3 scripts/seed-knowledge.py
./scripts/smoke.sh --mode demo
./scripts/demo.sh --scenario db-pool
```

The UI defaults to `http://127.0.0.1:8080/ui/incidents`. Sign in as `operator` or `viewer` with the generated password from the local `.env`. Demo uses a scripted investigator and deterministic embeddings. The workload, database, Kafka and MCP dependencies run as local services. See [the extended demo](docs/DEMO.md) for the other scenarios.

## IntelliJ

Import the root Maven reactor and select Java 21. Run `./scripts/infra-up.sh` to start PostgreSQL and Kafka. Create three Spring Boot configurations with the root directory as working directory and load the generated `.env` in each.

| Module | Main class | Default host port |
| --- | --- | --- |
| payment-simulator | `com.ravi.incidentcopilot.simulator.SimulatorApplication` | 8082 |
| ops-mcp-server | `com.ravi.incidentcopilot.ops.OpsApplication` | 8081 |
| incident-copilot-app | `com.ravi.incidentcopilot.copilot.CopilotApplication` | 8080 |

Start or debug them in the order shown. For infrastructure inspection, run `docker compose exec postgres psql -U postgres -d copilot -c 'SELECT id, state FROM copilot_demo.investigations'` or `docker compose exec kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server kafka:29092 --list`.

## Live configuration

Run `./scripts/prepare-models.sh` after starting native Ollama. Set `OLLAMA_BASE_URL`, `OLLAMA_EMBEDDING_MODEL=nomic-embed-text:v1.5` and the corresponding `EMBEDDING_MODEL_DIGEST`. The schema currently accepts 768-dimensional vectors. If debugging on the host, use `http://127.0.0.1:11434`. For Docker Desktop, the default is `http://host.docker.internal:11434`. On Linux ensure native Ollama is reachable from the container gateway.

Set `OLLAMA_CHAT_MODEL` for the local chat model. For hosted chat, provide an application-owned `OPENAI_API_KEY` and optionally set `OPENAI_CHAT_MODEL`. Use `./scripts/dev-up.sh --mode live --provider ollama` or `--provider openai`, seed the live collection, then run `./scripts/smoke.sh --mode live` and the [live replay comparison](docs/EVALUATION.md). Consult the checkpoint for verified checks and outstanding capability gates.

## Verify and stop

`./mvnw verify` includes container integration tests. Use `./mvnw verify -DskipITs` for compilation, packaging and non-container tests when Docker is unavailable. The SDK transport test opens a loopback socket. `./scripts/dev-down.sh` stops the local services and preserves data. See [the future AWS deployment plan](infra/aws/README.md).

An opt-in Linux container profile supplies Ollama if no native runtime is available. Run `./scripts/setup.sh`, then `docker compose --profile ollama up -d ollama`, and use `docker compose exec ollama ollama pull qwen2.5:7b` and `docker compose exec ollama ollama pull nomic-embed-text:v1.5`. Set `OLLAMA_BASE_URL=http://ollama:11434` for the copilot container. Native Ollama can use macOS acceleration. The container profile has no GPU mapping, so verify local inference latency and adjust the model for your hardware.
