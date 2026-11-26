ALTER TABLE investigations ADD COLUMN model_turns integer NOT NULL DEFAULT 0;
ALTER TABLE investigations ADD COLUMN tool_calls integer NOT NULL DEFAULT 0;
ALTER TABLE investigations ADD COLUMN started_at timestamptz;
ALTER TABLE investigations ADD COLUMN prompt_hash text;
ALTER TABLE investigations ADD COLUMN error_code text;
ALTER TABLE investigations ADD COLUMN provider text;
ALTER TABLE investigations ADD COLUMN chat_model text;

CREATE TABLE investigation_steps (
    investigation_id uuid NOT NULL REFERENCES investigations,
    sequence integer NOT NULL,
    kind text NOT NULL,
    status text NOT NULL,
    name text NOT NULL,
    payload jsonb NOT NULL,
    duration_ms bigint NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (investigation_id, sequence)
);
CREATE TABLE evidence_items (
    id uuid PRIMARY KEY,
    investigation_id uuid NOT NULL REFERENCES investigations,
    source text NOT NULL,
    source_key text NOT NULL,
    excerpt jsonb NOT NULL,
    content_hash text NOT NULL,
    captured_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (investigation_id,source_key)
);
CREATE TABLE reports (
    investigation_id uuid NOT NULL REFERENCES investigations,
    version integer NOT NULL,
    body jsonb NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (investigation_id, version)
);
