# Poison Messages

Service · payment-service  
Environment · local  
Kind · RUNBOOK  
Review · PUBLISHED

## Evidence to collect

Correlate INVALID_PAYMENT_EVENT and dead-letter records using original partition and offset.

## Interpretation

An unsupported schema can reach the DLT after bounded retries. Lag can normalize after the invalid offset is committed.

## Recovery and verification

Escalate for producer/schema review. Preserve the record identity and do not replay it automatically.
