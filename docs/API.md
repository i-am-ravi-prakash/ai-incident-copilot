# Local API

The browser console is at `/ui/incidents`. For `/api/v1`, send a bearer token from `API_VIEWER_TOKEN` or `API_OPERATOR_TOKEN`. A browser session cookie does not authorize API calls. GET routes permit both roles. Mutating routes require an operator, while knowledge search permits both roles.

| Route | Semantics |
| --- | --- |
| GET /api/v1/status | Mode, model configurations and whether live calls are configured |
| GET /api/v1/incidents?page=0&size=20 | Incident page in reverse creation order |
| POST /api/v1/incidents | Queue one initial investigation |
| GET /api/v1/incidents/{id} | Incident, investigations and proposals |
| GET /api/v1/investigations/{id} | Run state, counters and proposal identity |
| GET /api/v1/investigations/{id}/steps | Ordered investigation steps |
| GET /api/v1/investigations/{id}/evidence | Captured evidence IDs, values and hashes |
| GET /api/v1/investigations/{id}/report | Immutable typed report |
| POST /api/v1/investigations/{id}/cancel | Cancel before recovery starts |
| POST /api/v1/knowledge/ingestions | Queue approved plain text for ingestion |
| GET /api/v1/knowledge/ingestions/{id} | Inspect job status |
| POST /api/v1/knowledge/search | Send a query and optional semanticOnly flag |
| GET /api/v1/knowledge/documents/{id}/versions/{version} | Resolve immutable source |
| POST /api/v1/actions/{id}/approve | Bind approval to version and reason |
| POST /api/v1/actions/{id}/reject | Record rejection with a reason |
| POST /api/v1/actions/{id}/execute | Queue the stored proposal version |
| GET /api/v1/actions/{id} | Inspect proposal, approval and execution |
| GET /api/v1/action-executions/{id} | Inspect remote result and verification |
| POST /api/v1/evaluations | Submit scoped replay and named model configurations |
| GET /api/v1/evaluations/{id} | Poll replay result |

Pass `Idempotency-Key` for incident creation and approval, rejection or execution. The same actor, operation and key can retry the same request. Reusing it with a changed request conflicts. Incident create requires a UUID source event, payment-service/local scope, severity, summary, question and UTC window. `scripts/check-local.py` constructs a current example. Approve and reject accept `{"version":1,"reason":"Reviewed observed evidence"}`. Execute accepts `{"version":1}`.

An accepted asynchronous call returns 202 and a Location header. Missing credentials return 401, denied roles 403, missing resources 404 and state/idempotency conflicts 409. API failures use Problem Details and a correlation ID where available.

`GET /api/v1/openapi` returns the generated OpenAPI document. `POST /api/v1/incidents/{id}/investigations` accepts a follow-up question and optional model configuration and requires an idempotency key. `POST /api/v1/demo/scenarios` selects an allowlisted simulator scenario in demo mode.

Incident list filters accept optional `severity` and latest investigation `state`. Knowledge ingestion requires an `Idempotency-Key`. The bundled seeder polls all jobs to completion and reuses the content checksum.
