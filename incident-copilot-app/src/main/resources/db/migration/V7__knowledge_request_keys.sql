CREATE TABLE knowledge_requests (
    principal text NOT NULL,
    key text NOT NULL,
    payload_hash text NOT NULL,
    job_id uuid NOT NULL REFERENCES ingestion_jobs,
    PRIMARY KEY (principal, key)
);
