# Implementation map

| Concern | Implementation | Validation |
| --- | --- | --- |
| Mapping and intake | ServiceRegistry, IncidentIntake, AlertHooks, Flyway V8 | AlertHooksTest, integration suite |
| Logs and source | ProviderHttp, LogReader, SourceReader | LogReaderTest, SourceReaderTest |
| Scoped tools | InvestigationTool, operations MCP server | SDK tests, demo smoke |
| Model and evidence | AgentWorker, StackFrame, ScriptedInvestigator | scripted tests, Mac smoke |
| Retrieval | KnowledgeStore, MarkdownChunks | integration suite, seed script |
| Console and replay | incident-copilot-app, evaluation/cases | check-console.py, evaluate.sh |

See the [quick start](../../README.md#quick-start) for commands and the [validation log](PROJECT_PROGRESS.md) for recorded results.
