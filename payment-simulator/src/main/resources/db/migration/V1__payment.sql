CREATE TABLE processed_payments (
    id uuid PRIMARY KEY,
    amount_cents integer NOT NULL CHECK (amount_cents BETWEEN 1 AND 100000),
    duration_ms bigint NOT NULL CHECK (duration_ms >= 0),
    completed_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX payment_completed ON processed_payments (completed_at);

CREATE TABLE simulator_settings (
    id integer PRIMARY KEY CHECK (id = 1),
    revision bigint NOT NULL,
    held_connections integer NOT NULL CHECK (held_connections BETWEEN 0 AND 2),
    gateway_delay_ms integer NOT NULL CHECK (gateway_delay_ms BETWEEN 0 AND 1000)
);
INSERT INTO simulator_settings VALUES (1, 0, 0, 0);

CREATE TABLE configuration_history (
    revision bigint PRIMARY KEY,
    held_connections integer NOT NULL,
    gateway_delay_ms integer NOT NULL,
    changed_at timestamptz NOT NULL DEFAULT now()
);
INSERT INTO configuration_history (revision, held_connections, gateway_delay_ms) VALUES (0, 0, 0);

CREATE TABLE payment_observations (
    id uuid PRIMARY KEY,
    observed_at timestamptz NOT NULL DEFAULT now(),
    level text NOT NULL,
    code text NOT NULL,
    correlation_id text NOT NULL,
    duration_ms bigint NOT NULL DEFAULT 0,
    kafka_partition integer NOT NULL,
    kafka_offset bigint NOT NULL
);
CREATE INDEX recent_payment_observations ON payment_observations (observed_at);
CREATE UNIQUE INDEX one_dead_letter_per_offset ON payment_observations(kafka_partition, kafka_offset)
WHERE code = 'PAYMENT_DEAD_LETTERED';

CREATE TABLE simulator_operations (
    id uuid PRIMARY KEY,
    request_hash text NOT NULL,
    action text NOT NULL CHECK (action IN ('RESTORE_DB_POOL','RESTORE_GATEWAY')),
    revision bigint NOT NULL REFERENCES configuration_history,
    accepted_at timestamptz NOT NULL DEFAULT now()
);
