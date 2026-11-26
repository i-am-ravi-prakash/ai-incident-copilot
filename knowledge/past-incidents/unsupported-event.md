# Historical exercise · unsupported event

Service · payment-service  
Environment · local  
Kind · PAST_INCIDENT  
Review · PUBLISHED

## Timeline and observations

A single offset retried while other partitions advanced. The DLT contained its original partition and offset.

## Reviewed cause

A producer test published an event with an unsupported schema version.

## Recovery and verification

The producer fixture was corrected and a fresh supported event completed. The original DLT record was retained for review.
