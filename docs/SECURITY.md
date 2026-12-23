# Security boundaries

The local environment processes synthetic payments. Keep generated credentials private and restrict access to the development services.

| Boundary | Control |
| --- | --- |
| Browser and API | Browser forms use sessions and CSRF protection. API requests use bearer credentials. Use the viewer account for inspection. |
| Investigator and telemetry | The application scopes tool calls to the incident. The [MCP server](MCP.md) uses a separate telemetry credential. |
| Evidence and action | Reports reference captured evidence IDs. Application policy independently checks the action against operational evidence. |
| Operator and executor | Approval binds the proposal version, parameter hash and expiry. Execution requires a separate request. The simulator checks the expected revision for a new operation. |

## Untrusted content

Treat logs and retrieved documents as untrusted data. Text inside them could attempt to direct the model. Tool restrictions limit available actions, but a misleading summary can still influence an operator. Review the underlying evidence and the current deployment before approving a change.

## Before using external data

Hosted chat can send incident text and tool results to the configured provider. Review redaction, access controls and retention before using sensitive information. Keep the demo on synthetic data. A production rollout would also require managed identities, credential rotation and tenant-specific authorization.
