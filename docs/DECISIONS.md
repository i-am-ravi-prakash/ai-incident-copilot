# Design decisions

- Use a shared service registry with an immutable incident snapshot. Explicit revision selection works without deployment integrations. Operators must update the mapping at release time.
- Keep provider credentials in the MCP service. Use narrow read tools instead of giving the model a shell or a general HTTP client.
- Store reviewed knowledge and vectors with version metadata in PostgreSQL. Filter by service and environment before ranking. This trades cross-service recall for predictable scope.
- End with recommendations for an engineer. No application-specific recovery policy is safe across arbitrary services.
- Preserve applied Flyway migrations and historical data. V8 handles upgrades. Archived examples are excluded from current seeds and replay.
