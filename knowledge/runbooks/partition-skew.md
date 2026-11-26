# Partition Skew

Service · payment-service  
Environment · local  
Kind · RUNBOOK  
Review · PUBLISHED

## Evidence to collect

Compare per-partition backlog and input key distributions.

## Interpretation

A high total backlog concentrated in one partition can indicate uneven distribution. First rule out a consumer assigned only to that partition.

## Recovery and verification

Compare partition lag after a controlled representative load.
