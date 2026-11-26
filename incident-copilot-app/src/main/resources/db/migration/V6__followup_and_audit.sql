CREATE TABLE followup_requests (
    principal text NOT NULL,
    key text NOT NULL,
    payload_hash text NOT NULL,
    investigation_id uuid NOT NULL REFERENCES investigations DEFERRABLE INITIALLY DEFERRED,
    PRIMARY KEY (principal,key)
);
CREATE TABLE audit_events (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    actor text NOT NULL,
    operation text NOT NULL,
    aggregate_id uuid,
    outcome text NOT NULL,
    trace_id text,
    created_at timestamptz NOT NULL DEFAULT now()
);

ALTER TABLE investigations ADD COLUMN followup_question text;
