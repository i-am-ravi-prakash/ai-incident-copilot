# Reviewed knowledge

Use the knowledge page or POST /api/v1/knowledge/ingestions with an operator bearer token and unique Idempotency-Key. Submit reviewed text only. The source key is local to a service and environment.

```json
{"service":"catalog","environment":"local","sourceKey":"lookup","title":"Lookup failures","kind":"RUNBOOK","content":"# Lookup failures\nCheck the first application frame and inspect missing records."}
```

Poll /api/v1/knowledge/ingestions/{jobId}. The worker splits Markdown by heading and stores a checksum, immutable version, text offsets and vectors. Only a complete new version can replace a published one. Prior versions remain available at /api/v1/knowledge/documents/{documentId}/versions/{versionId}.

POST /api/v1/knowledge/search with service, environment, query and optionally strategy (HYBRID, STRICT_HYBRID, LEXICAL or SEMANTIC). Search filters both SQL branches by scope, active version and embedding collection. Hybrid retrieval combines cosine and lexical rankings, relaxes eligible empty lexical results and diversifies up to six chunks. Agent retrieval always takes scope from the incident.

Demo vectors are deterministic. Live vectors use the configured 768-dimensional Nomic model with distinct search prefixes and a pinned digest. The model and preprocessing identity isolate collections. Re-index under each new embedding identity. The seed command uses only the catalog and notifications directories and excludes historical archives and evaluation labels.
