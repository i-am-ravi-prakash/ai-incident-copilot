#!/usr/bin/env bash
set -euo pipefail
psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" \
  --set=copilot_password="$COPILOT_DB_PASSWORD" --set=simulator_password="$SIMULATOR_DB_PASSWORD" <<'SQL'
CREATE ROLE copilot LOGIN PASSWORD :'copilot_password';
CREATE ROLE simulator LOGIN PASSWORD :'simulator_password';
CREATE DATABASE copilot OWNER copilot;
CREATE DATABASE simulator OWNER simulator;
REVOKE CONNECT ON DATABASE copilot FROM PUBLIC;
REVOKE CONNECT ON DATABASE simulator FROM PUBLIC;
GRANT CONNECT ON DATABASE copilot TO copilot;
GRANT CONNECT ON DATABASE simulator TO simulator;
\connect copilot
CREATE EXTENSION vector;
SQL
