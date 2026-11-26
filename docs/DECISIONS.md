# Decisions

- **Boot 3.5 and Spring AI 1.1.** The documented compatible version pair supports Java 21 and the verified SDK transport. See [Technology stack](TECH_STACK.md).
- **Explicit JDBC for claims and retrieval.** PostgreSQL exposes locking and vector/text statements directly. The SQL is visible and tested through the same queries used by the applications.
- **Stable operation identities.** The simulator converges on stored desired state. Network failures can be reconciled without issuing a new operation identity.
- **Read-only MCP.** Discovery and evidence use MCP. Synchronous recovery uses the simulator's narrow executor-only HTTP endpoint.
- **Small-corpus exact search.** Exact vector search makes retrieval easier to inspect. An approximate-index comparison remains future verification work.
- **Separate score annotations.** The model sees evidence and question only. Disposition/action matching and human claim review serve different evaluation purposes.
