# Read-only workflow

A new run moves from QUEUED to RUNNING. A valid cited report ends in ANALYSIS_COMPLETE. Missing evidence, model failure or an expired budget leads to ESCALATED. An operator can cancel an active investigation. A follow-up creates a separate run under the original snapshot.

There is no approval, execution or service mutation endpoint. Recommendations are text for human review. A resolved webhook notification does not establish recovery and is ignored. Old action records are retained for audit. Flyway V8 escalates old unfinished investigations so they cannot be resumed against unrelated services. Old investigations without a mapping require a new incident.
