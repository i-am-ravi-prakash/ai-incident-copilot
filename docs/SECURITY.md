# Trust boundaries

Deploy one instance per trusted operator group. Viewers can read reports across registered services. The service registry limits investigation inputs, and does not implement tenant access control. Treat reports, stored excerpts, historical records and traces as sensitive. Restrict database access and define retention before connecting real systems.

Use separate random credentials for webhook intake, the operator API, viewers and MCP. Keep Compose on loopback. For a hosted contact point terminate TLS at a trusted gateway with authentication, payload limits and rate limiting. Rotate the shared webhook token if exposed. Duplicate detection is scoped to the event identity. It does not authenticate a payload signature. Restrict Kafka publication to trusted producers.

Configure only trusted log hosts and read-only GitHub credentials. Allowlist the smallest useful source subtree. Filter secrets and personal data before ingestion. Pattern redaction is best effort and can both miss secrets and obscure useful evidence. Keep sensitive data out of IDs, labels, filenames, metadata and queries. Live model providers may receive alert text, log messages, code and retrieved documents. Review provider policy and organizational permissions first.

Treat all external text as untrusted. The model cannot change the repository, revision, scope or log window, execute source, or run remediation. A prompt injection can still distort a diagnosis. Check the cited lines and confirm the deployed revision independently.
