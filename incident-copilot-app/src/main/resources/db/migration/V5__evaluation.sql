CREATE TABLE evaluation_runs (
    id uuid PRIMARY KEY,
    state text NOT NULL CHECK (state IN ('QUEUED','RUNNING','COMPLETE','FAILED')),
    execution_mode text NOT NULL,
    request jsonb NOT NULL,
    result jsonb,
    created_at timestamptz NOT NULL DEFAULT now(),
    lease_until timestamptz,
    attempts integer NOT NULL DEFAULT 0
);
