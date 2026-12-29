#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
if [[ $# -ne 2 && $# -ne 4 ]] || [[ "$1" != "--mode" ]]; then
  printf '%s\n' 'Usage: scripts/dev-up.sh --mode demo | --mode live --provider ollama|openai' >&2
  exit 2
fi
docker info --format '{{.ServerVersion}}' >/dev/null
docker compose version >/dev/null
./scripts/setup.sh
case "$2" in
  demo)
    [[ $# -eq 2 ]]
    export APP_MODE=demo CHAT_MODEL_CONFIG_ID=demo-investigator EMBEDDING_PROVIDER=demo OPENAI_API_KEY=
    ;;
  live)
    [[ $# -eq 4 && "$3" == --provider ]]
    export APP_MODE=live EMBEDDING_PROVIDER=ollama
    case "$4" in
      ollama) export CHAT_MODEL_CONFIG_ID=local-investigator OPENAI_API_KEY= ;;
      openai) export CHAT_MODEL_CONFIG_ID=hosted-investigator ;;
      *) printf '%s\n' 'Unknown provider' >&2; exit 2 ;;
    esac
    ;;
  *) printf '%s\n' 'Unknown mode' >&2; exit 2 ;;
esac
if ! java -version 2>&1 | grep -Eq 'version "21([.+"]|$)'; then
  printf '%s\n' 'Set JAVA_HOME and PATH to a Java 21 JDK.' >&2
  exit 2
fi
GATEWAY_DIR=$(docker compose config --format json | python3 -c 'import json,sys; print(json.load(sys.stdin)["services"]["incident-context-gateway"]["build"]["context"])')
export GATEWAY_DIR
if [[ ! -x "$GATEWAY_DIR/mvnw" ]]; then
  echo 'Set GATEWAY_DIR to the incident-context-gateway checkout.' >&2
  exit 1
fi
(cd "$GATEWAY_DIR" && ./mvnw -B -ntp clean package -DskipTests)
./mvnw -B -ntp clean package -DskipTests
docker compose up -d --build --wait --wait-timeout 180
for binding in incident-context-gateway:8081 incident-copilot-app:8080; do
  endpoint=$(docker compose port "${binding%:*}" "${binding#*:}")
  ready=false
  for attempt in {1..45}; do
    if curl --fail --silent --max-time 2 "http://$endpoint/actuator/health" >/dev/null; then
      ready=true
      break
    fi
    sleep 2
  done
  if [[ "$ready" != true ]]; then
    printf 'Readiness failed on port %s. Check docker compose ps and local logs.\n' "$endpoint" >&2
    exit 1
  fi
done
printf 'Local %s stack ready at http://%s/ui/incidents\n' "$APP_MODE" "$endpoint"
