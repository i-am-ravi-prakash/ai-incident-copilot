# Connect alerts, logs and a repository

Set **SERVICE_REGISTRY** in the private root `.env` as one single-quoted JSON array. This replaces the gateway’s built-in catalog and notifications examples. Each service/environment pair is unique. Substitute a real repository, source directory and full lowercase commit SHA.

```dotenv
SERVICE_REGISTRY='[{"service":"search","environment":"production","logs":"loki","repository":"example/search","root":"src","revision":"0123456789abcdef0123456789abcdef01234567","deployed":false}]'
LOKI_URL=https://logs.example.org
```

- Use an empty root to allow supported source files throughout the repository. Use a subdirectory to restrict visibility in a monorepo. Set `deployed` to true only after matching the commit to the deployment. An alert cannot override this mapping. There is no automatic release discovery.
- For GitHub.com, configure `COPILOT_GITHUB_TOKEN` with read-only contents access for selected private repositories. Public reads can use anonymous access with lower limits.
- For Loki, configure the server base URL and optional `LOKI_TOKEN`. Streams must carry exact `service` and `environment` labels. For Datadog, use `logs:"datadog"`, configure `DD_URL` for your site, `DD_API_KEY` and a logs-read `DD_APP_KEY`. Records must include the service and matching env tag.
- Restart both services after changes. Never include credentials in the registry. Provider hosts come exclusively from administrator settings. The built-in demo and seed commands require example scopes.
- Use `./scripts/dev-up.sh --mode live --provider ollama` with the configured embedding model and digest, or use demo mode to test transport with scripted checks. For a custom registry submit your own alert and knowledge. Local demo scripts assume the bundled services.

- File input uses `logs:"file"` and a read-only mount at /evidence/{service}/{environment}/application.log in the gateway. Use one timestamped file per scope. For optional PostgreSQL diagnostics or a local source snapshot see the incident-context-gateway operating guide.

## Authenticated HTTP ingestion

Use JSON with a dedicated `Authorization: Bearer <WEBHOOK_TOKEN>` header. Send hooks to the gateway on port 8081. The Copilot API tokens cannot submit hooks. A hook token cannot browse investigations. The default bind is loopback. Use authenticated TLS ingress if a hosted provider needs to reach the endpoint. Never publish the development server directly.

For `POST /api/v1/hooks/generic` and `POST /api/v1/hooks/datadog`, configure a custom payload with a stable alert ID, event time (ISO UTC or Unix seconds/milliseconds), service, environment, severity and title. For Datadog, map the alert fields and tags into this shape. The adapter does not assume a default Datadog notification template.

```json
{"id":"search-301","service":"search","environment":"production","severity":"P1","timestamp":"2026-12-28T12:00:00Z","title":"Search error rate increased"}
```

For `POST /api/v1/hooks/grafana`, configure the contact point with service and environment labels. Each firing alert becomes one incident. Resolved entries are skipped. A fingerprint plus start time identifies the occurrence within a scope.

```json
{"alerts":[{"status":"firing","fingerprint":"abc","startsAt":"2026-12-28T12:00:00Z","labels":{"service":"search","environment":"production","severity":"critical","alertname":"Search failures"},"annotations":{"summary":"Search endpoint is returning HTTP 500"}}]}
```

Webhooks use a 15-minute lookback ending at the alert timestamp. Batches are atomic, up to 50 alerts and 64 KiB. Responses are HTTP 202 arrays of eventId objects. Repeat identical inputs reuse the ID. A 202 means durable enqueue. Poll the Copilot on port 8080 using a viewer token and GET /api/v1/events/{eventId} to resolve incidentId and investigationId. Until Kafka delivery and intake complete this lookup returns 404. Conflicting content returns 409. Invalid scopes return 400.

## Operator API

Use the separate API_OPERATOR_TOKEN and a unique Idempotency-Key header for manual creation, follow-ups and knowledge ingestion. With the default example registry, post this body to `/api/v1/incidents` (choose a fresh UUID and time window for new incidents).

```json
{"sourceEventId":"67c7a557-a71d-4733-a42f-230faff35d22","service":"catalog","environment":"local","severity":"HIGH","summary":"Catalog error","question":"Which source line and evidence support the failure?","windowStart":"2026-12-28T11:45:00Z","windowEnd":"2026-12-28T12:00:00Z"}
```

Viewers can use API_VIEWER_TOKEN for GET requests. Inspect `/api/v1/status`, `/api/v1/incidents`, `/api/v1/investigations/{id}`, and the latter's `/steps`, `/evidence` and `/report` endpoints. The authenticated OpenAPI document is available at `/api/v1/openapi`. Check [retrieval](RAG.md) for ingestion and search.

Kafka clients publish an AlertRaised v1 JSON envelope to `ops.alerts.v1` with eventId (UUID), source, occurredAt, correlationId, schemaVersion (1), eventType and payload (service, environment, severity, summary, windowStart, windowEnd). Invalid records go to `ops.alerts.dlt.v1` with sanitized metadata. Only trusted producers should have broker access.
