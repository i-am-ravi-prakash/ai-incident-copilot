CREATE TABLE incidents (
    id uuid PRIMARY KEY,
    source text NOT NULL,
    source_event_id uuid NOT NULL,
    service text NOT NULL CHECK (service = 'payment-service'),
    environment text NOT NULL CHECK (environment = 'local'),
    severity text NOT NULL CHECK (severity IN ('LOW','MEDIUM','HIGH','CRITICAL')),
    summary text NOT NULL,
    question text NOT NULL,
    window_start timestamptz NOT NULL,
    window_end timestamptz NOT NULL,
    occurred_at timestamptz NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    payload_hash text NOT NULL,
    CHECK (window_start < window_end),
    UNIQUE (source, source_event_id)
);

CREATE TABLE investigations (
    id uuid PRIMARY KEY,
    incident_id uuid NOT NULL REFERENCES incidents,
    initial_run boolean NOT NULL DEFAULT true,
    state text NOT NULL CHECK (state IN ('QUEUED','RUNNING','ANALYSIS_COMPLETE','WAITING_APPROVAL','READY_TO_EXECUTE','RECOVERING','VERIFYING','RESOLVED','ESCALATED','FAILED','CANCELLED')),
    model_config_id text NOT NULL,
    execution_mode text NOT NULL,
    prompt_version text NOT NULL,
    checkpoint jsonb NOT NULL DEFAULT '{}',
    fence bigint NOT NULL DEFAULT 0,
    lease_owner uuid,
    lease_expires_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX one_initial_investigation ON investigations (incident_id) WHERE initial_run;
CREATE INDEX investigation_queue ON investigations (state, created_at);

CREATE TABLE inbox_events (
    event_id uuid PRIMARY KEY,
    payload_hash text NOT NULL,
    handled_at timestamptz NOT NULL DEFAULT now()
);
CREATE TABLE outbox_events (
    id uuid PRIMARY KEY,
    incident_id uuid NOT NULL REFERENCES incidents,
    event_type text NOT NULL,
    payload jsonb NOT NULL,
    attempts integer NOT NULL DEFAULT 0,
    next_attempt_at timestamptz NOT NULL DEFAULT now(),
    created_at timestamptz NOT NULL DEFAULT now(),
    published_at timestamptz
);
CREATE INDEX unpublished_events ON outbox_events (next_attempt_at, created_at) WHERE published_at IS NULL;
CREATE TABLE idempotency_records (
    principal text NOT NULL,
    endpoint text NOT NULL,
    key text NOT NULL,
    payload_hash text NOT NULL,
    incident_id uuid NOT NULL REFERENCES incidents DEFERRABLE INITIALLY DEFERRED,
    created_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (principal, endpoint, key)
);
