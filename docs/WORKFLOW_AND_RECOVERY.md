# Workflow and recovery

```mermaid
stateDiagram-v2
    [*] --> QUEUED
    QUEUED --> RUNNING
    RUNNING --> WAITING_APPROVAL
    RUNNING --> ANALYSIS_COMPLETE
    RUNNING --> ESCALATED
    WAITING_APPROVAL --> READY_TO_EXECUTE
    WAITING_APPROVAL --> ANALYSIS_COMPLETE
    READY_TO_EXECUTE --> RECOVERING
    RECOVERING --> VERIFYING
    RECOVERING --> ESCALATED
    VERIFYING --> RESOLVED
    VERIFYING --> ESCALATED
```

`RecoveryService` locks the investigation while recording an authenticated operator decision. Approval binds to proposal version, parameter hash and expiry. Execute allocates a single operation UUID transactionally and transitions to recovery. Pre-execution states can be cancelled. The simulator checks identity before revision when retrying the same operation and persists its desired settings and ledger together.

`RecoveryWorker` reads a fresh baseline through MCP. It reconciles with the executor-only simulator endpoint and uses the same UUID for retries. Simulator reconciliation converges on desired state after restart. The worker observes at least three fresh samples over at least ten seconds. It requires additional unique completions, zero targeted timeouts after the action, and lower lag if the baseline had backlog. A missing measurement or an expired approval can escalate the operation. The remote result and verification observations are stored separately.
