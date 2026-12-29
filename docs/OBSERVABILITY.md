# Observability

Check /actuator/health on both processes, then use the authenticated console to inspect investigation steps, evidence, run state and errors. Use `docker compose logs --tail 100 incident-copilot-app incident-context-gateway` locally. Avoid sharing unreviewed logs.

For optional tracing, run `./scripts/tracing-demo.sh` with Docker and network access for the Java agent and Jaeger image. The overlay instruments both JVMs and sends OTLP traces to Jaeger. Open http://127.0.0.1:16686 and inspect the application and MCP spans. Run `python3 scripts/check-observability.py` against fresh demo traffic. Trace data is ephemeral.

Stop the overlay with `docker compose -f compose.yaml -f compose.tracing.yaml stop`. The main smoke test runs without tracing.
