# Incident processing under failure

A single investigation crosses Kafka, PostgreSQL, MCP and the simulator. Each boundary has a different retry strategy. See the [service diagram](ARCHITECTURE.md) and [recovery lifecycle](WORKFLOW_AND_RECOVERY.md).

| Failure window | How the system handles it |
| --- | --- |
| Intake commits before Kafka acknowledgement | Redelivery encounters the stored deduplication identity. |
| Outbox publication succeeds before the database marks it published | The relay may publish again. Downstream consumers must tolerate duplicates. |
| A worker pauses beyond its lease | Another worker can reclaim the run. The original worker must still own a valid lease and fence to finish. |
| A model request is interrupted | A subsequent attempt can reuse stored evidence, but inference may repeat and incur additional cost. |
| Execution succeeds before an HTTP response is lost | The worker reconciles with the simulator using the same operation UUID. |
| A change is accepted while payments remain unhealthy | Fresh measurements determine whether to resolve or escalate. |

## Scaling questions

For a larger workload, first measure Kafka lag, queue age, lease expirations, PostgreSQL lock waits and model latency separately. Adding consumers can drain the intake queue while increasing the investigation backlog. Test a burst of duplicate alerts and a burst of distinct incidents independently.

Before adding workers, bound concurrent inference by provider capacity and reserve capacity for recovery verification. Benchmark exact retrieval against an approximate index on the same labeled queries. Record recall and latency together. These are proposed experiments. The local demo establishes no throughput target.
