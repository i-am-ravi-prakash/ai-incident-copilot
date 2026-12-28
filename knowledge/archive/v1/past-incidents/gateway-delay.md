# Historical exercise · gateway delay

Service · payment-service  
Environment · local  
Kind · PAST_INCIDENT  
Review · PUBLISHED

## Timeline and observations

Timeouts appeared soon after a stub update. Durations clustered around the consumer timeout.

## Reviewed cause

The stub delay exceeded the deadline while database queries remained responsive.

## Recovery and verification

The stub delay returned to its prior setting. New completions and a matching error-free interval confirmed the outcome.
