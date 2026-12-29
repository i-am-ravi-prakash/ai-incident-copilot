#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
if [[ -e .env ]]; then
  chmod 600 .env
  if ! grep -q '^WEBHOOK_TOKEN=' .env; then
    printf '\nWEBHOOK_TOKEN=%s\n' "$(openssl rand -hex 32)" >> .env
  fi
  if ! grep -q '^GATEWAY_DB_PASSWORD=' .env; then
    printf '\nGATEWAY_DB_PASSWORD=%s\n' "$(openssl rand -hex 32)" >> .env
  fi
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
KAFKA_BOOTSTRAP_SERVERS=127.0.0.1:9092
OPS_MCP_URL=http://127.0.0.1:8081
ENV
for name in GATEWAY_DB_PASSWORD POSTGRES_ADMIN_PASSWORD COPILOT_DB_PASSWORD OPS_MCP_TOKEN WEBHOOK_TOKEN API_VIEWER_TOKEN API_OPERATOR_TOKEN UI_VIEWER_PASSWORD UI_OPERATOR_PASSWORD; do
  printf '%s=%s\n' "$name" "$(openssl rand -hex 32)" >> "$temporary"
done
ln "$temporary" .env
