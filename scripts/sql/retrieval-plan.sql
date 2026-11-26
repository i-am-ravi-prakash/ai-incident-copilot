-- Local demo only. Builds a session-local corpus copy for plan experiments.
\set ON_ERROR_STOP on
CREATE TEMP TABLE retrieval_experiment AS
SELECT c.id,c.embedding
FROM copilot_demo.document_chunks c JOIN copilot_demo.knowledge_documents d ON d.published_version=c.version_id
JOIN copilot_demo.embedding_collections e ON e.id=d.collection_id AND e.mode='demo'
WHERE d.service='payment-service' AND d.environment='local';
ANALYZE retrieval_experiment;
SELECT count(*) AS active_chunks FROM retrieval_experiment;
SELECT embedding::text AS query_vector FROM retrieval_experiment ORDER BY id LIMIT 1 \gset
EXPLAIN (ANALYZE, BUFFERS)
SELECT id FROM retrieval_experiment
ORDER BY embedding OPERATOR(public.<=>) :'query_vector'::public.vector LIMIT 6;
CREATE INDEX retrieval_experiment_hnsw ON retrieval_experiment
USING hnsw (embedding public.vector_cosine_ops) WITH (m=16,ef_construction=64);
SET hnsw.ef_search = 40;
SET enable_seqscan = off;
EXPLAIN (ANALYZE, BUFFERS)
SELECT id FROM retrieval_experiment
ORDER BY embedding OPERATOR(public.<=>) :'query_vector'::public.vector LIMIT 6;
CREATE TEMP TABLE approximate_neighbors AS
SELECT id FROM retrieval_experiment
ORDER BY embedding OPERATOR(public.<=>) :'query_vector'::public.vector LIMIT 6;
SET enable_indexscan = off;
SET enable_seqscan = on;
CREATE TEMP TABLE exact_neighbors AS
SELECT id FROM retrieval_experiment
ORDER BY embedding OPERATOR(public.<=>) :'query_vector'::public.vector LIMIT 6;
SELECT count(*) AS matched_neighbors,
       (SELECT count(*) FROM exact_neighbors) AS exact_neighbors
FROM approximate_neighbors JOIN exact_neighbors USING (id);
