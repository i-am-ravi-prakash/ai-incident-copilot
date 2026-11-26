#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
case "${1:-}" in
  healthy|db-pool|downstream-timeout|poison-message) scenario=$1 ;;
  *) printf '%s\n' 'Usage: scripts/simulator-scenario.sh healthy|db-pool|downstream-timeout|poison-message' >&2; exit 2 ;;
esac
if [[ ! -r .env ]]; then
  printf '%s\n' 'Run scripts/setup.sh first.' >&2
  exit 2
fi
source .env
base=${SIMULATOR_URL:-http://127.0.0.1:8082}/internal/v1
request() {
  curl --silent --show-error --fail --max-time 15 --config - "$@" <<CURL
header = "Authorization: Bearer $SIMULATOR_CONTROL_TOKEN"
header = "Content-Type: application/json"
CURL
}
request -d "{\"name\":\"$scenario\"}" "$base/control/scenarios"
printf '\n'
if [[ "$scenario" != poison-message ]]; then
  request -d '{"count":120,"intervalMs":100}' "$base/control/load"
  printf '\n'
fi
