# Kafka Lag

Service · payment-service  
Environment · local  
Kind · RUNBOOK  
Review · PUBLISHED

## Evidence to collect

Compare committed offsets and end offsets per partition for payments.requested.v1.

## Interpretation

Committed-offset lag estimates backlog. It can increase because of higher input rate or because processing stalls. Missing committed offsets are unknown.

## Recovery and verification

Compare consumer completion, producer rate and the direction of backlog under bounded load.
