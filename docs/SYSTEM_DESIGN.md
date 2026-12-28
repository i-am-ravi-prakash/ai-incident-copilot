# System design and interview guide

## What happens if an alert arrives twice?

The source and event ID identify the occurrence. The intake transaction stores the incident and its queued investigation together. Matching retries return existing IDs. A different payload under the same key conflicts. A broker delivery or a model call can repeat after a crash. Consumers should deduplicate lifecycle events.

## How does a stack trace become evidence?

A service and environment resolve to a configured target. A worker reads logs within the incident window. For an unambiguous Java frame it searches for the filename, reads the surrounding lines at the configured SHA and records excerpts. A matching filename alone cannot establish causality. Duplicate filenames, generated code and a mismatch with the deployed revision weaken the hypothesis.

## Why use MCP and RAG together?

MCP exposes a bounded interface to operational evidence. Retrieval supplies reviewed background knowledge. A runbook can explain a symptom without proving it occurred. The report links claims to evidence IDs so an engineer can check them. The application controls authorization, tool arguments, budgets and persistence. The live model chooses investigative steps and interprets results.

## What limits throughput?

A slow provider can occupy a worker and exhaust the deadline. Leases permit recovery and fence obsolete writers. Monitor queue age, provider errors and tool latency before adding workers. Model concurrency, GitHub quotas, large repository trees and database vector scans can limit scaling. A larger deployment would need admission controls per provider and tenant-specific access policies.
