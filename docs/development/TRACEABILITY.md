# Requirements and verification

| Area | Implementation | Verification |
| --- | --- | --- |
| Reactor and SDK compatibility | root BOM, wrapper, standalone applications | Maven build, SDK Streamable HTTP negotiation |
| Manual and Kafka intake | IncidentIntake, IntakeKafka, V1 | IntakeDatabaseIT duplicates, conflict, outbox relay |
| Bearer roles and sessions | IntakeSecurity, IncidentBrowser | IntakeSecurityTest, runtime smoke |
| Payment and faults | PaymentWorkload, SimulatorSettings, KafkaLag | scenario scripts, measured pool and gateway/DLT observations |
| Knowledge and provenance | KnowledgeStore, MarkdownChunks, V2 | Unicode offsets, active-version integration test, local HNSW plan |
| Scripted and native investigation | AgentWorker, AgentModels, Report, AgentTools | scripted tests, scoped citations, live checks pending |
| MCP boundary | OpsTools, McpAccess, AgentTools | actual SDK tooling, unauthorized and out-of-scope requests, resources, prompt, runtime smoke |
| Recovery isolation | RecoveryService, RecoveryWorker, simulator ledger | hash binding, approval/expiry/concurrent execute integration, fresh verification |
| Replay and scores | ReplayEvaluation, EvaluationEndpoint, scripts/run-evaluation.py | forty-case action policy, dataset validation, local replay |
| Ops and delivery | Compose, Maven verify workflow, README, AWS plan | check exact results in [the project log](PROJECT_PROGRESS.md) |

The current harness directly tests action/disposition matching and syntactic evidence scope. Factual entailment remains a human review task. Real provider quality, live embedding dimensions and cost are separate acceptance gates.
