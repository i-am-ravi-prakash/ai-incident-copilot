# Architecture

```mermaid
flowchart LR
    Browser --> Copilot
    API --> Copilot
    Copilot --> CopilotDB[(Copilot PostgreSQL and pgvector)]
    Copilot --> Models[Configured chat and embedding provider]
    Copilot -->|Read-only MCP| Operations
    Operations -->|Telemetry credential| Simulator
    Copilot -->|Approved predefined operation| Simulator
    Simulator --> SimulatorDB[(Simulator PostgreSQL)]
    Simulator <--> Kafka
    Kafka -->|Alerts| Copilot
    Copilot -->|Lifecycle outbox| Kafka
```

`incident-contracts` holds transport DTOs and the operation hash. The simulator owns payment results, telemetry, settings and the remote operation ledger. The copilot owns incidents, evidence, documents, approvals, executions and evaluation runs. Both use separate database roles and Flyway locations.

The API uses bearer credentials and stateless authorization. Browser forms use session authentication and CSRF. The operations server exchanges only read-only data. The recovery worker receives an executor token that the model and MCP server never receive. The packaged application images exclude the evaluation dataset and labels. The local evaluation runner submits one visible replay bundle per job and reads annotations after the response.

A short intake transaction writes the deduplication record, incident, initial run and lifecycle outbox event. PostgreSQL fencing protects worker writes after a lease expires. Kafka acknowledges the consumer record after the listener's database transaction. The relay acknowledges Kafka publication before setting the outbox publication time. A process failure across a broker/database boundary can redeliver data.

The copilot stores successful operator audit entries via JPA within its recovery transaction. JDBC keeps the row claims, ranked retrieval and guarded transitions explicit. Actuator liveness is separate from the overall health indicator, which checks the database and local operations dependency. The operations service checks simulator health, and the simulator checks its PostgreSQL and Kafka dependencies.
