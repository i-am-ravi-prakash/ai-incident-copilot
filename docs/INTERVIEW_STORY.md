# Interview story

## 60 seconds

I built a Java 21 payment incident copilot. It investigates synthetic payments flowing through Kafka, captures read-only telemetry over MCP, searches reviewed runbooks in PostgreSQL, and stores a typed report with evidence IDs. An operator approves a specific recovery proposal. A separate executor applies a simulator operation and checks fresh payment completions, timeouts and lag before recording resolution. Demo mode uses scripted interpretation, while the live adapters use Spring AI.

## Five minutes

1. Show the simulator's payment pool and separate control connection pool. Explain how a single synthetic dependency failure can reduce consumer throughput.
2. Follow an alert through inbox deduplication, queued investigation and lifecycle outbox.
3. Open the investigation trace and explain how a native tool request passes through the application gateway and MCP. Show the captured IDs and the immutable knowledge offsets.
4. Open the proposal and show approval, a separate execute request and the stable operation identity. Explain how remote acceptance can precede a timeout and how the ledger supports reconciliation.
5. Compare a fixture replay check with a real environment test. Discuss remaining validation before using any model quality, runtime or cost figures.

Report measured outcomes only with their conditions. This project models local synthetic incidents and provides no production impact figures.
