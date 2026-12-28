ALTER TABLE incidents DROP CONSTRAINT incidents_service_check,
                      DROP CONSTRAINT incidents_environment_check,
                      ADD CONSTRAINT service_format CHECK (service ~ '^[A-Za-z0-9][A-Za-z0-9._-]{0,79}$'),
                      ADD CONSTRAINT environment_format CHECK (environment ~ '^[A-Za-z0-9][A-Za-z0-9._-]{0,79}$'),
                      ADD COLUMN mapping jsonb;

ALTER TABLE inbox_events ADD COLUMN source text NOT NULL DEFAULT 'payment-monitor';
ALTER TABLE inbox_events ALTER COLUMN source DROP DEFAULT;
ALTER TABLE inbox_events DROP CONSTRAINT inbox_events_pkey, ADD PRIMARY KEY (source,event_id);

-- Preserve old reports and audit rows. No running legacy task may execute against a new target.
UPDATE investigations SET state='ESCALATED', error_code='LEGACY_SCOPE_RETIRED', updated_at=now(),
    lease_owner=NULL, lease_expires_at=NULL, fence=fence+1
WHERE state IN ('QUEUED','RUNNING','WAITING_APPROVAL','READY_TO_EXECUTE','RECOVERING','VERIFYING');
