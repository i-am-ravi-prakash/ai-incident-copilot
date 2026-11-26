CREATE TABLE action_proposals (
    id uuid PRIMARY KEY,
    investigation_id uuid NOT NULL UNIQUE REFERENCES investigations,
    report_version integer NOT NULL,
    version integer NOT NULL CHECK (version = 1),
    action_type text NOT NULL CHECK (action_type IN ('RESTORE_DB_POOL','RESTORE_GATEWAY')),
    expected_revision bigint NOT NULL CHECK (expected_revision >= 0),
    parameter_hash text NOT NULL,
    reason text NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    FOREIGN KEY (investigation_id, report_version) REFERENCES reports (investigation_id, version)
);
CREATE TABLE approvals (
    proposal_id uuid PRIMARY KEY REFERENCES action_proposals,
    proposal_version integer NOT NULL,
    parameter_hash text NOT NULL,
    principal text NOT NULL,
    decision text NOT NULL CHECK (decision IN ('APPROVED','REJECTED')),
    reason text NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    expires_at timestamptz NOT NULL
);
CREATE TABLE action_executions (
    id uuid PRIMARY KEY,
    proposal_id uuid NOT NULL UNIQUE REFERENCES action_proposals,
    request_hash text NOT NULL,
    phase text NOT NULL CHECK (phase IN ('BASELINE','REMOTE','VERIFYING','RESOLVED','ESCALATED')),
    baseline jsonb,
    observations jsonb NOT NULL DEFAULT '[]',
    remote_result jsonb,
    failure_code text,
    next_attempt_at timestamptz NOT NULL DEFAULT now(),
    started_at timestamptz NOT NULL DEFAULT now(),
    verification_started_at timestamptz,
    updated_at timestamptz NOT NULL DEFAULT now(),
    fence bigint NOT NULL DEFAULT 0
);
CREATE TABLE action_requests (
    principal text NOT NULL,
    operation text NOT NULL,
    key text NOT NULL,
    hash text NOT NULL,
    result_id uuid NOT NULL,
    PRIMARY KEY (principal, operation, key)
);
