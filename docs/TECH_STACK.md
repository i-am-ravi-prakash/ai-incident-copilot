# Technology stack

Selected on 2026-11-26. Java 21, Spring Boot 3.5.15, Spring AI 1.1.8 and Maven 3.9.11. The Spring AI release identifies the Boot version and MCP SDK 0.18.3. Maven Central returned HTTP 200 for the Spring AI BOM. See [Spring AI release announcement](https://spring.io/blog/2026/06/12/spring-ai-1-1-8-1-0-9-avaialble-now/), [Boot release announcement](https://spring.io/blog/2026/06/10/spring-boot-3-5-15-available-now/) and [Spring AI 1.1 MCP client reference](https://docs.spring.io/spring-ai/reference/1.1/api/mcp/mcp-client-boot-starter-docs.html).

Use Spring AI provider libraries directly so provider beans can be constructed conditionally without enabling the unused providers' starter auto-configuration. Chat and embedding adapters remain to be implemented.

The resolved Maven tree contains Spring Framework 6.2.19, Jackson 2.21.4, Spring AI 1.1.8 and MCP SDK 0.18.3. Boot manages compiler plugin 3.14.1, resources plugin 3.3.1 and Surefire 3.5.6. The wrapper uses plugin 3.3.4 and distribution 3.9.11. The loopback SDK test negotiated MCP protocol 2025-11-25.

Local Compose pins `pgvector/pgvector:0.8.1-pg17` and `apache/kafka:3.9.1`. Image pulls and actual broker/database startup remain unverified. Kafka uses a single KRaft broker with separate host and container listeners. PostgreSQL creates separate databases and login roles and initializes pgvector in the copilot database.

Springdoc OpenAPI 2.10.1 provides the authenticated OpenAPI endpoint. [Springdoc compatibility matrix](https://springdoc.org/v2/faq.html)

The runtime image uses Eclipse Temurin `21.0.11_10-jre` (multi-platform manifest `sha256:c8e00005c840f4e15a98dee36caf8b7be1e385350d63f4eb4a91e465bffa98a1`, resolved locally). The host Maven Wrapper builds the three jars once before Compose assembles the runtime images. This avoids rebuilding the reactor separately in each container build.

The generic local chat candidate is `qwen2.5:7b`. Ollama marks the tag as tool-capable and reports a 4.7 GB artifact. The default hosted candidate is `gpt-4.1-mini`. Provider documentation describes function calling. The code registers both candidates; application-level native calls and structured-report capability have yet to be measured. [Ollama model tag](https://ollama.com/library/qwen2.5:7b) [OpenAI model reference](https://developers.openai.com/api/docs/models/gpt-4.1-mini)

Local image digests observed on 2026-11-26

| Image | Digest |
| --- | --- |
| pgvector/pgvector:0.8.1-pg17 | `sha256:3e8b3adfd27b5707128f60956f62a793c3c9326ea8cfaf0eab7adccb5d700b21` |
| apache/kafka:3.9.1 | `sha256:4ceccc577f03f51f6af8dbfda55194d0d892f4fa7913ffbded567ce3895622ed` |

The optional Ollama profile pins `ollama/ollama:0.13.5`. The CPU-only container served real embeddings but failed the end-to-end chat check on an 8 GB M1. The [Mac launcher](development/SETUP.md#apple-silicon-with-8-gb) uses native Metal with Qwen 2.5 1.5B and a 4096-token context. [Ollama release](https://github.com/ollama/ollama/releases/tag/v0.13.5)
