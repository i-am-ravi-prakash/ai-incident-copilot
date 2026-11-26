# Operations MCP

The standalone `OpsApplication` uses Spring AI 1.1.8 and Java SDK 0.18.3 with Streamable HTTP on `/mcp`. The SDK transport test negotiated protocol 2025-11-25.

Run the server on port 8081 with generated `OPS_MCP_TOKEN` and `SIMULATOR_TELEMETRY_TOKEN`. Configure `SIMULATOR_URL` if the simulator uses another address. Connect an SDK client or an Inspector server-side proxy to `http://127.0.0.1:8081/mcp` with an `Authorization: Bearer` header whose value comes from `.env`. Browser Origin headers are rejected. The local token is scoped development authentication.

Tools accept service `payment-service`, environment `local`, UTC `from` and `to` within a 24-hour window, and an integer `limit`. List the tools for their individual limits. The copilot supplies trusted scope and uses only the six configured tool names. Resources use the `service://payment-service/` URI prefix. The prompt accepts `summary`, `from` and `to`.

Run `./mvnw -pl ops-mcp-server test` to test authentication and discovery, resource reads and prompt retrieval. The test probe is a fixture. Real simulator telemetry requires the local PostgreSQL and Kafka stack.
