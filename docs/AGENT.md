# Investigation workflow

The worker reads the alert summary, question, service, environment, revision and time window. Live Spring AI chat uses native tool calls with internal automatic execution disabled. AgentTools validates arguments and attaches the snapshot. The versioned investigator prompt treats external text as data. A structured report distinguishes observations, hypotheses, missing evidence and a suggested next step.

Limits per investigation are 8 model turns, 12 tools, 3 calls per turn and one repair attempt per worker session. Leases last 150 seconds with a heartbeat every 20 seconds. The deadline is 600 seconds for local chat and 180 seconds otherwise. On restart a new worker can reclaim an expired lease and reuse evidence. Model calls can repeat. The transcript is not fully reconstructed. A failed provider produces an explicit error with no scripted fallback.

Report validation enforces known, distinct evidence IDs, disjoint supporting and conflicting citations, knowledge source types, and a nonempty log citation for completed analysis. Provenance checks cannot establish that a model interpreted evidence correctly. Review the exact excerpts and deployment provenance. No model output grants authorization.

The scripted adapter matches a single Java-style stack frame, resolves a unique path and checks for the corresponding line. Its null-reference and timeout examples are intentionally limited. It escalates ambiguous or missing evidence. The live model may choose different tools.

For live investigations, an unambiguous Java frame in log results can trigger a bounded filename lookup and line read. These operations consume the same tool budget. The model receives the captured source context and can still escalate.

After citation validation, a completed report also needs a non-contradicted hypothesis with supporting evidence IDs. If the model supplies only observations, the application preserves them, removes the unsupported summary and recommendations, and escalates for review. The same guard applies to replay. It does not prove the meaning of a cited claim.
