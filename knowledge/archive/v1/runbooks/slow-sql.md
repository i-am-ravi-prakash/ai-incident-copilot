# Slow Sql

Service · payment-service  
Environment · local  
Kind · RUNBOOK  
Review · PUBLISHED

## Evidence to collect

Compare acquisition time with query execution and check PostgreSQL wait events.

## Interpretation

Slow queries can occupy the pool even when no connection leak exists. Look for a changed plan or blocking transaction.

## Recovery and verification

Capture a query sample and wait evidence before prioritizing a query or transaction change.
