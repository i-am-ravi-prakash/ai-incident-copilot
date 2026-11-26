# Investigation agent

`AgentWorker` reads scope and the time window from the incident record. It stores the prompt hash, leases and fenced counters in PostgreSQL. `AgentModels` selects one named configuration. Demo mode runs `ScriptedInvestigator` against returned evidence. In live mode the Spring AI adapter emits native tool calls with internal tool execution disabled. The worker validates the model arguments, invokes `AgentTools`, stores the result and returns a tool-response message.

The model can select six read-only operations and a single local knowledge query. Java supplies service, environment and time window. Tool authority comes from the application allowlist. Reports are limited in size and validated against evidence IDs captured for that investigation. After an invalid final response, a live run has one repair opportunity. The prompt asks for distinct observations, hypotheses and unknowns.

The worker reserves model/tool budget before work. A restart preserves counters and captured evidence. The native conversation is recreated and cached reads can be reused. An interrupted provider request can be repeated. Tool and model stages are bounded by timeout and supported provider behavior still requires opt-in smoke verification.
