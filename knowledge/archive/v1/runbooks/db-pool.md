# Db Pool

Service · payment-service  
Environment · local  
Kind · RUNBOOK  
Review · PUBLISHED

## Evidence to collect

Check connection acquisition timeouts and compare pending threads with active connections and pool capacity.

## Interpretation

A full pool with acquisition timeouts can block the consumer before SQL executes. Check recent changes and consider why connections are retained.

## Recovery and verification

Use the simulator’s approved RESTORE_DB_POOL operation. Check fresh completion counts, pool headroom and declining lag.
