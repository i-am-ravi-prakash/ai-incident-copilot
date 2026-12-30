#!/usr/bin/env bash
# Native Apple Silicon inference, independent of the Docker Ollama profile.
set -euo pipefail
cd "$(dirname "$0")/.."
docker info --format '{{.ServerVersion}}' >/dev/null
export PATH="$PWD/.local/ollama-0.13.5:$PATH"
command -v ollama >/dev/null || ./scripts/install-ollama-mac.sh
export OLLAMA_CHAT_MODEL=${OLLAMA_CHAT_MODEL:-qwen2.5:1.5b}
export OLLAMA_CONTEXT_SIZE=4096
export OLLAMA_PORT=${OLLAMA_PORT:-11435}
[[ "$OLLAMA_PORT" =~ ^[0-9]{1,5}$ ]] || exit 2
export OLLAMA_HOST="127.0.0.1:$OLLAMA_PORT"
export COMPOSE_FILE="compose.yaml:compose.mac.yaml${TELEMETRY_NETWORK:+:compose.telemetry.yaml}"
./scripts/setup.sh
if ! curl -fsS --max-time 20 "http://$OLLAMA_HOST/api/tags" >/dev/null 2>&1; then
  mkdir -p .local
  OLLAMA_NUM_PARALLEL=1 OLLAMA_MAX_LOADED_MODELS=1 nohup ollama serve >.local/ollama.log 2>&1 </dev/null &
  pid=$!
  ready=false
  for i in {1..30}; do
    kill -0 "$pid" 2>/dev/null || { echo 'Check .local/ollama.log' >&2; exit 1; }
    if curl -fsS --max-time 2 "http://$OLLAMA_HOST/api/tags" >/dev/null 2>&1; then ready=true; break; fi
    sleep 1
  done
  [[ "$ready" == true ]] || { echo "Ollama startup timed out" >&2; exit 1; }
  printf '%s %s\n' "$pid" "$OLLAMA_PORT" > .local/native-ollama.pid
  echo "Native Ollama started on $OLLAMA_HOST (PID $pid)."
fi
for model in nomic-embed-text:v1.5 "$OLLAMA_CHAT_MODEL"; do
  ollama show "$model" >/dev/null 2>&1 || ollama pull "$model"
done
./scripts/validate-ollama.sh --native
