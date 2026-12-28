# Retry Storm

Service · payment-service  
Environment · local  
Kind · RUNBOOK  
Review · PUBLISHED

## Evidence to collect

Count failures and retry attempts over equal windows. Check the first observed failure.

## Interpretation

A high attempt rate can amplify a dependency outage. Multiple attempts can refer to the same payment.

## Recovery and verification

Reduce incoming load and verify dependency recovery before increasing throughput.
