# Local demonstration

Use Java 21, Docker with Compose, Python 3 and OpenSSL. Start the daemon before starting this project.

```bash
./scripts/dev-up.sh --mode demo
python3 scripts/seed-knowledge.py
./scripts/smoke.sh --mode demo
./scripts/demo.sh --scenario db-pool
```

Open `http://127.0.0.1:8080/ui/incidents` and use the generated operator account. Open the latest incident to inspect report citations and simulator observations. The automated scenario script makes distinct approval and execute requests. The report mode is scripted and the measurements originate from the local synthetic workload.

For the extended walkthrough, run `./scripts/demo.sh --scenario downstream-timeout` and `./scripts/demo.sh --scenario poison-message` independently. The invalid payment case escalates without an automatic replay. Run `./scripts/evaluate.sh --mode demo --max-cases 5` for deterministic replay and the local claim review export. Live performance and quality require separate configured models.

If startup returns an unavailable Docker socket, start Docker Desktop. If an endpoint is in use, set `COPILOT_PORT`, `OPS_PORT`, `SIMULATOR_PORT`, `POSTGRES_PORT` or `KAFKA_PORT` as applicable. Use `docker compose ps` and `docker compose logs --tail 100` to identify a failing component. Readiness depends on the local services. An MCP unauthorized response should be checked against the matching copilot/server token and allowed host. Stop with `./scripts/dev-down.sh`, which preserves data.

The browser console includes knowledge ingestion and inspection, immutable source views and replay result inspection. Evaluation requests can be initiated from the local runner.

On 2026-11-26 the default Compose startup, smoke and all three scenarios passed. The pool and gateway scenarios resolved on fresh verification samples. The poison scenario escalated. A separate restart preserved completed run and operation identities and report checksums. See [the progress checkpoint](development/PROJECT_PROGRESS.md) for commands, limitations and the live-model gates.
