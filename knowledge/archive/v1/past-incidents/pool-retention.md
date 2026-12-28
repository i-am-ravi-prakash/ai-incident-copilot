# Historical exercise · pool retention

Service · payment-service  
Environment · local  
Kind · PAST_INCIDENT  
Review · PUBLISHED

## Timeline and observations

After an integration load test, acquisition failures rose while the pool stayed fully active.

## Reviewed cause

A test held its connections past the end of processing.

## Recovery and verification

The held connections were released. New committed results appeared and the backlog fell during bounded load.
