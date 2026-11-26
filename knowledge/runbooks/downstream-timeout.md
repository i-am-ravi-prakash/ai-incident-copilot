# Downstream Timeout

Service · payment-service  
Environment · local  
Kind · RUNBOOK  
Review · PUBLISHED

## Evidence to collect

Compare GATEWAY_TIMEOUT events, observed duration and last known healthy latency.

## Interpretation

A network dependency can block completion while the database still accepts connections. Look for a timeout-duration cluster and a recent stub configuration change.

## Recovery and verification

The approved RESTORE_GATEWAY operation returns the local stub to healthy delay. Verify completions and comparable timeout windows.
