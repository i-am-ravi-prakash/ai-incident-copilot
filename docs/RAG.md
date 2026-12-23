# Knowledge and retrieval

`KnowledgeStore` queues operator-submitted text, embeds outside its publishing transaction, and writes the complete immutable version before switching the active pointer. Collection identity incorporates mode, model, digest, preprocessing and dimension. Citation offsets are Java UTF-16 indices into the stored source version.

Run `python3 scripts/seed-knowledge.py` with the application and generated local configuration ready. This submits 12 runbooks, eight synthetic histories and one topology page. The script explicitly selects the published seed directories.

Retrieval uses up to 20 cosine candidates and up to 20 PostgreSQL full-text candidates in the active collection and service scope. Reciprocal rank fusion uses 60, then drops overlapping spans, limits each document to two chunks, and returns up to six hits. The semantic-only request skips the lexical branch. The default query uses exact vector search.

The deterministic demo vector uses signed word hashing. Its ranking has no measured semantic quality. Live configuration requires the Ollama `nomic-embed-text:v1.5` tag and a configured digest. The adapter checks the actual returned dimension against the current 768-column schema and prefixes queries and documents separately. The local validation run checked a 768-dimensional nonzero vector and ingested all 21 seed documents. [Ollama model tag](https://ollama.com/library/nomic-embed-text%3Av1.5)

After seeding the default demo schema, run `docker compose exec -T postgres psql -U postgres -d copilot < scripts/sql/retrieval-plan.sql` for an exact/HNSW query-plan experiment. The script copies active scoped demo vectors into a session-local table. It records its corpus size, uses `m=16`, `ef_construction=64`, and `ef_search=40`, and forces the HNSW candidate plan for inspection. This experiment creates no persistent index and does not establish a speedup.

On 2026-11-26 the temporary comparison ran with 83 active demo chunks. The forced HNSW query returned all six exact neighbors for one query. This single-query plan check uses deterministic vectors and supplies no evidence about live semantic quality or comparative performance.

### Controlled comparison

With a seeded application, run `python3 scripts/score-retrieval.py`. The search API accepts an optional `strategy` field. SEMANTIC skips full text, LEXICAL skips embedding, STRICT_HYBRID preserves the original all-terms lexical query, and HYBRID also tries a bounded OR query when ordinary prose returns no lexical hits. Quoted phrases, OR and exclusions retain their explicit semantics. HYBRID prefers one hit per source before filling unused slots with non-overlapping second chunks. Equal scores use source key and chunk offset for stable ordering across re-ingestion. Existing `semanticOnly` clients still work.

The runner sends the same visible question for each strategy and reads the relevance labels afterward. Recall counts distinct annotated documents in the first three or six chunks. Reciprocal rank uses the first matching chunk. Latency includes HTTP and model warmup. Compare quality within the same mode and corpus.
