# Implementation map

| Concern | Implementation | Validation |
| --- | --- | --- |
| Mapping and intake | ServiceRegistry, IncidentIntake, gateway AlertHooks, Flyway V8 | AlertHooksTest, integration suite |
| Logs and source | Gateway ProviderHttp, LogReader, SourceReader | LogReaderTest, SourceReaderTest |
| Scoped tools | InvestigationTool, gateway MCP server | SDK tests, demo smoke |
| Model and evidence | AgentWorker, StackFrame, ScriptedInvestigator | scripted tests, Mac smoke |
| Retrieval | KnowledgeStore, MarkdownChunks | integration suite, seed script |
| Console and replay | incident-copilot-app, evaluation/cases | check-console.py, evaluate.sh |

See the [quick start](SETUP.md#quick-start) for commands and the [validation log](PROJECT_PROGRESS.md) for recorded results.
