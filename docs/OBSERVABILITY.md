# Investigation observability

Open **Observability** from the incident list as a viewer or operator. The dashboard reads persisted investigations and step records from the past 24 hours in the current execution mode. State counts use investigation creation time. Step counts use step creation time. P95 measures completed steps only. A failed investigation can end before a step is recorded, so inspect the recent errors as well. A cached read is counted separately from a successful remote call.

## Local distributed traces

From the repository root, with Docker running, run the following commands on a demo stack.

```bash
./scripts/tracing-demo.sh
python3 scripts/check-observability.py
```

The launcher switches the Compose project to demo mode, downloads a pinned OpenTelemetry Java agent into the ignored local directory, builds the three services and starts Jaeger. The agent instruments HTTP requests, Kafka and selected worker methods. The collector accepts OTLP over the Compose network. The application still uses its own correlation ID for investigation logs. A queued job or later verification poll can begin a new trace.

Open [Jaeger](http://127.0.0.1:16686) and select `incident-copilot-app`. Look for the path from the investigation through the MCP service to the simulator. The checker verifies viewer login and searches for all three service names in one recent trace. To inspect the recovery path, run `./scripts/demo.sh --scenario db-pool` and look for the separate recovery worker spans.

Jaeger stores up to 2,000 traces in memory. Its UI has no authentication and binds to loopback. Use only synthetic local data. Traces can include endpoint paths and identifiers. Logs and metrics export are disabled for the agent. Stop this stack without deleting its volumes using the same Compose project name and files.

```bash
docker compose -f compose.yaml -f compose.tracing.yaml stop
```
