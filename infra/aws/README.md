# Future AWS deployment

This is a planning document. The project runs locally.

| Area | Single-host demonstration | Shared deployment |
| --- | --- | --- |
| Compute | Private EC2 host with Compose and restricted access | Separate ECS services, private subnets, health checks and immutable ECR images |
| Database | Local volume with deliberate encrypted backup | PostgreSQL on RDS after verifying the engine version supports pgvector, separate roles and database owners |
| Kafka | Single local KRaft broker, ephemeral demo availability | Deliberately size MSK or another supported Kafka service, with auth, private network paths and retention alarms |
| Documents | PostgreSQL stores current bounded inputs | Versioned private S3 source objects if needed and DB-backed metadata |
| Models | Hosted configuration or separately reachable Ollama | Route through approved private egress or a dedicated host with measured model CPU/GPU capacity |
| Identity | Local generated credentials | Scoped SSO/OIDC for browser and APIs, a scoped service identity for MCP and execution |
| Operations | Loopback ports over an approved access channel | TLS, CloudWatch logs, metrics and alarms, restore drills and audited access |

Before rollout, decide environment ownership and budget; verify RDS extensions and model endpoint access; create separate credentials in Secrets Manager; plan schema migration, backup and rollback; and test least privilege and recovery samples in an isolated environment. Provision no public simulator or MCP endpoint. Keep benchmark labels outside deployable images.

Cleanup should disable traffic, take or explicitly waive a final backup, stop workloads, then remove compute, database, broker, buckets and secrets according to their retention requirements. Verify remaining snapshots, images and log groups against the account's cost and access policies.
