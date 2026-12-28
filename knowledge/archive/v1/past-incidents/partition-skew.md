# Historical exercise · partition skew

Service · payment-service  
Environment · local  
Kind · PAST_INCIDENT  
Review · PUBLISHED

## Timeline and observations

One partition accumulated backlog during otherwise healthy processing.

## Reviewed cause

A generator reused one routing key, concentrating traffic in a single partition.

## Recovery and verification

A representative key distribution restored balanced input during an equivalent test.
