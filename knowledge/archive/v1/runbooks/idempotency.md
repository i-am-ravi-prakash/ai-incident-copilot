# Idempotency

Service · payment-service  
Environment · local  
Kind · RUNBOOK  
Review · PUBLISHED

## Evidence to collect

Compare unique payment identifiers and database results with delivery attempts.

## Interpretation

Repeated Kafka delivery can occur after successful persistence. A unique result key protects one logical payment result.

## Recovery and verification

Verify completion using unique persisted results rather than raw listener invocation counts.
