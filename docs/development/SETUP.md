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

## Apple Silicon with 8 GB

Use `./scripts/mac-live.sh` from the repository root with Docker Desktop running. This targets Apple Silicon, Java 21, a current Docker Compose v2 supporting `!reset`, Python 3, curl and OpenSSL. It reuses existing Compose volumes and credentials. It does not edit a preexisting `.env`. Stop an existing Docker Ollama container if it is consuming memory. Avoid running a second copy of the application stack.

The launcher uses a local CLI from `.local/ollama-0.13.5` or your PATH. If neither exists, it installs the checksum-verified [official macOS archive](https://github.com/ollama/ollama/releases/tag/v0.13.5) into that ignored directory. Model weights use Ollama's model directory or an exported `OLLAMA_MODELS` directory. The CLI checks for the two model tags before pulling. The launcher uses loopback port 11435 to coexist with an independent desktop app on 11434. Export `OLLAMA_PORT` to select another free port.

Native Ollama uses Metal, with one loaded model and one parallel request when started by this launcher. Embedding queries can cause the chat weights to reload. A 4096-token context limits memory but can constrain longer investigations. The Compose override bounds the Java heaps, allows one active investigation, and uses Docker Desktop's built-in host DNS. No model port is published to the LAN. Model choice, tool execution and report validation follow the normal live path.

The smoke check prints the investigation ID, state, model turns and evidence count. Check the matching trace and inspect observations against their cited measurements. The viewer and operator passwords are in the generated `.env`. Use the printed console URL if the default port is overridden.

- If Docker cannot connect, start Docker Desktop and run `docker info`.
- If Ollama cannot start, inspect `.local/ollama.log`. On cold starts, Metal initialization can take several seconds.
- For `MODEL_TIMEOUT`, check whether other applications are using memory and confirm the active runner with `OLLAMA_HOST=127.0.0.1:11435 .local/ollama-0.13.5/ollama ps` while a request runs. Use `ollama` if installed on PATH.
- For `MODEL_UNREACHABLE`, check the server port and Docker Desktop host connectivity. For `MODEL_HTTP_*` or `MODEL_REQUEST_FAILED`, inspect the local server logs. The step stores an error code without copying request bodies or credentials.
- To repeat just the investigation, use `./scripts/smoke.sh --mode live`. To stop this Compose stack and its launcher-owned server, use `./scripts/mac-stop.sh`. A preexisting server is left running. Run the live launcher again after stopping. Plain `docker compose up` can revert to demo defaults.
