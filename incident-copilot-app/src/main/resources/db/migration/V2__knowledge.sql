CREATE TABLE embedding_collections (
    id text PRIMARY KEY,
    mode text NOT NULL CHECK (mode IN ('demo','live')),
    provider text NOT NULL,
    model text NOT NULL,
    digest text NOT NULL,
    dimension integer NOT NULL CHECK (dimension = 768),
    preprocessing text NOT NULL
);

CREATE TABLE knowledge_documents (
    id uuid PRIMARY KEY,
    source_key text NOT NULL,
    service text NOT NULL,
    environment text NOT NULL,
    collection_id text NOT NULL REFERENCES embedding_collections,
    published_version uuid,
    UNIQUE (source_key, service, environment, collection_id)
);

CREATE TABLE knowledge_versions (
    id uuid PRIMARY KEY,
    document_id uuid NOT NULL REFERENCES knowledge_documents,
    checksum text NOT NULL,
    title text NOT NULL,
    kind text NOT NULL CHECK (kind IN ('RUNBOOK','PAST_INCIDENT','TOPOLOGY')),
    content text NOT NULL,
    published_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (document_id, checksum),
    UNIQUE (document_id, id)
);
ALTER TABLE knowledge_documents ADD FOREIGN KEY (id, published_version)
    REFERENCES knowledge_versions (document_id, id);

CREATE TABLE document_chunks (
    id uuid PRIMARY KEY,
    version_id uuid NOT NULL REFERENCES knowledge_versions,
    chunk_index integer NOT NULL,
    heading text NOT NULL,
    start_offset integer NOT NULL,
    end_offset integer NOT NULL CHECK (end_offset > start_offset),
    chunk_text text NOT NULL,
    embedding public.vector(768) NOT NULL,
    search_vector tsvector GENERATED ALWAYS AS
        (to_tsvector('simple', heading || ' ' || chunk_text)) STORED,
    UNIQUE (version_id, chunk_index)
);
CREATE INDEX chunk_lexical ON document_chunks USING gin (search_vector);

CREATE TABLE ingestion_jobs (
    id uuid PRIMARY KEY,
    collection_id text NOT NULL REFERENCES embedding_collections,
    source_key text NOT NULL,
    checksum text NOT NULL,
    input jsonb NOT NULL,
    state text NOT NULL CHECK (state IN ('QUEUED','RUNNING','COMPLETE','FAILED')),
    attempt integer NOT NULL DEFAULT 0,
    lease_until timestamptz,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    document_id uuid,
    version_id uuid,
    error_code text,
    UNIQUE (collection_id, source_key, checksum)
);
