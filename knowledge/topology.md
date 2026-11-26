# Local payment topology

Service · payment-service  
Environment · local  
Kind · TOPOLOGY  
Review · PUBLISHED

## Processing path

The bounded synthetic producer sends events to payments.requested.v1. The payment-workers-v1 consumer checks the event version, uses the payment connection pool, calls the delayed local stub, and writes a unique completion record in PostgreSQL. Retried records can reach payments.requested.dlt.v1.

## Operational boundary

The control and measurement pool is independent of the payment connection pool. Kafka lag is calculated from end and committed offsets. Read-only evidence is separate from recovery. Only an authorized and approved operation may request a revision-bound change.
