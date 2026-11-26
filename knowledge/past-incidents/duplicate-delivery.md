# Historical exercise · duplicate delivery

Service · payment-service  
Environment · local  
Kind · PAST_INCIDENT  
Review · PUBLISHED

## Timeline and observations

A record appeared in the consumer twice after an interrupted offset commit.

## Reviewed cause

The first attempt had already written the unique payment result.

## Recovery and verification

The second delivery reused the result identity. The database showed one completed payment row.
