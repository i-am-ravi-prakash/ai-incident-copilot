# Rebalances

Service · payment-service  
Environment · local  
Kind · RUNBOOK  
Review · PUBLISHED

## Evidence to collect

Look for assignment changes and interruptions in offset commits across multiple partitions.

## Interpretation

Repeated rebalances can lower throughput. A single restart or membership change may be expected.

## Recovery and verification

Record rebalance frequency and check whether processing resumes once membership stabilizes.
