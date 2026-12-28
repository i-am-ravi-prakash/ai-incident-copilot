# Historical exercise · slow query

Service · payment-service  
Environment · local  
Kind · PAST_INCIDENT  
Review · PUBLISHED

## Timeline and observations

After a database image change, payment duration increased but connection acquisition initially stayed healthy.

## Reviewed cause

The SQL statement spent most of its time waiting for a lock held by a migration test.

## Recovery and verification

The test transaction was closed. Statement timing and payment completion returned to their prior local ranges.
