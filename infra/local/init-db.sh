#!/usr/bin/env bash
set -euo pipefail
psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" \
  --set=copilot_password="$COPILOT_DB_PASSWORD" <<'SQL'
CREATE ROLE copilot LOGIN PASSWORD :'copilot_password';
CREATE DATABASE copilot OWNER copilot;
REVOKE CONNECT ON DATABASE copilot FROM PUBLIC;
GRANT CONNECT ON DATABASE copilot TO copilot;
\connect copilot
CREATE EXTENSION vector;
SQL
