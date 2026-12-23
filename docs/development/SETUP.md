# Development setup

Start with the [local demo](../../README.md#quick-start) to generate credentials. Run commands from the repository root.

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

Set `OLLAMA_CHAT_MODEL` for the local chat model. For hosted chat, provide an application-owned `OPENAI_API_KEY` and optionally set `OPENAI_CHAT_MODEL`. Use `./scripts/dev-up.sh --mode live --provider ollama` or `--provider openai`, seed the live collection, then run `./scripts/smoke.sh --mode live` and the [live replay comparison](../EVALUATION.md). Consult [the checkpoint](PROJECT_PROGRESS.md) for verified checks and outstanding capability gates.

## Containerized Ollama

An opt-in Linux container profile supplies Ollama if no native runtime is available. Run `./scripts/setup.sh`, then `docker compose --profile ollama up -d ollama`, and use `docker compose exec ollama ollama pull qwen2.5:7b` and `docker compose exec ollama ollama pull nomic-embed-text:v1.5`. Set `OLLAMA_BASE_URL=http://ollama:11434` for the copilot container. Native Ollama can use macOS acceleration. The container profile has no GPU mapping, so verify local inference latency and adjust the model for your hardware.

After pulling both models into the Compose service, run `./scripts/validate-ollama.sh`. Set `OLLAMA_CHAT_MODEL` to the exact installed tag for a smaller model. The script reads the served model digests, probes for a finite nonzero 768-dimensional vector, starts the application in live mode, seeds the collection and requires a model observation citing MCP evidence. A fallback report fails this check. This probe does not score factual accuracy or invoke a recovery action.

For a CPU-only Compose host with limited memory, the Ollama service defaults to one loaded model and one parallel request. Switching between chat and embeddings can require reloading weights. Set `OLLAMA_CONTEXT_SIZE=4096` for a smaller context during a smoke test. The default is 16384 and the supported range is 4096 to 16384. A small window can truncate tool history. Treat missing citations as a failed check.

To isolate provider compatibility, start only the Ollama service with the desired model pulled. The following explicit test uses the application's actual Spring AI adapter and tool schemas. It requires exactly one native database metrics call with an empty argument object. It does not execute that tool or validate a complete investigation.

```bash
OLLAMA_CHAT_MODEL=qwen2.5:1.5b ./mvnw -pl incident-copilot-app -am -Dtest=OllamaToolProbe -Dsurefire.failIfNoSpecifiedTests=false test
```
