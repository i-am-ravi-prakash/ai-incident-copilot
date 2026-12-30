# Model Context Protocol

The separate Incident Context Gateway uses Streamable HTTP at /mcp on port 8081 and a dedicated OPS_MCP_TOKEN. Host validation and origin rejection protect local access. The SDK client negotiates its version at initialization and discovers tools before use. Run `./mvnw verify` in the gateway repository for executable authenticated calls, denied requests, registry resources and the investigate-incident prompt.

| Tool | Model arguments | Bounds |
| --- | --- | --- |
| ops_search_logs | Optional literal query | Filter up to 50 hosted records or a 1 MiB file tail to 8 messages of 600 characters |
| code_search | Optional filename substring | First 20 matching paths in the registered subtree |
| code_read | Exact path in query and optional line | Only regular source blobs up to 160 KB, five lines before and ten after |
| code_changes | None | Up to five scoped patches at the pinned SHA |
| ops_service_metrics | None | Up to five Prometheus summaries for a registered scope and time window |
| ops_database_diagnostics | None | Current connection, visible active and lock-wait counts for enabled scopes |
| search_knowledge | Query | Six scoped chunks, local to the Copilot |

The server validates the complete configured mapping and window. Provider requests have fixed host settings, no redirects and a 1 MiB response cap. Large recursive GitHub trees can exceed the cap, and patch lists may be partial. Code search matches names and paths. It does not parse syntax trees. The replay adapter reports synthetic evidence explicitly. Empty matches differ from failed steps.

An operator enables metrics per service with `"metrics":true` in the gateway registry. Existing scopes omit this flag. The model cannot set the provider URL, choose labels or supply PromQL. Missing samples are unknown. A zero sample is a measurement. The gateway prioritizes recent warnings and errors in the eight returned log entries.
