# Dead Letter

Service · payment-service  
Environment · local  
Kind · RUNBOOK  
Review · PUBLISHED

## Evidence to collect

Check original topic, partition, offset and bounded retry details.

## Interpretation

A DLT is evidence of processing failure. A DLT entry alone does not identify the first exception or establish whether valid records also failed.

## Recovery and verification

Inspect limited structured observations and ask a human to determine disposition.
