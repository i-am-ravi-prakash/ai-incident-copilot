# Historical exercise · consumer restart

Service · payment-service  
Environment · local  
Kind · PAST_INCIDENT  
Review · PUBLISHED

## Timeline and observations

All assigned partitions paused briefly around a local consumer restart.

## Reviewed cause

The group reassigned partitions and the committed offsets advanced after startup.

## Recovery and verification

No settings changed. A subsequent observation confirmed continued processing.
