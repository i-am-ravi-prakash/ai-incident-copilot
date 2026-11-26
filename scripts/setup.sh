#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
if [[ -e .env ]]; then
  chmod 600 .env
  exit 0
fi
umask 077
temporary=$(mktemp .env.XXXXXX)
trap 'rm -f "$temporary"' EXIT
cat > "$temporary" <<'ENV'
APP_MODE=demo
CHAT_PROVIDER=demo
CHAT_MODEL_CONFIG_ID=demo-investigator
EMBEDDING_PROVIDER=demo
EMBEDDING_MODEL=demo-test-embedding-v1
EMBEDDING_DIMENSIONS=768
COPILOT_DB_SCHEMA=copilot_demo
COPILOT_DB_URL=jdbc:postgresql://127.0.0.1:5432/copilot
COPILOT_DB_USER=copilot
SIMULATOR_DB_URL=jdbc:postgresql://127.0.0.1:5432/simulator
SIMULATOR_DB_USER=simulator
KAFKA_BOOTSTRAP_SERVERS=127.0.0.1:9092
OPS_MCP_URL=http://127.0.0.1:8081
ENV
for name in POSTGRES_ADMIN_PASSWORD COPILOT_DB_PASSWORD SIMULATOR_DB_PASSWORD OPS_MCP_TOKEN SIMULATOR_TELEMETRY_TOKEN SIMULATOR_EXECUTOR_TOKEN SIMULATOR_CONTROL_TOKEN API_VIEWER_TOKEN API_OPERATOR_TOKEN UI_VIEWER_PASSWORD UI_OPERATOR_PASSWORD; do
  printf '%s=%s\n' "$name" "$(openssl rand -hex 32)" >> "$temporary"
done
ln "$temporary" .env
