#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
docker compose -f compose.yaml -f compose.mac.yaml stop
file=.local/native-ollama.pid
if [[ -f "$file" ]]; then
  read -r pid port < "$file"
  if [[ "$pid" =~ ^[0-9]+$ && "$port" =~ ^[0-9]+$ ]] &&
     [[ $(ps -p "$pid" -o comm=) == *ollama ]] &&
     lsof -a -p "$pid" -iTCP:"$port" -sTCP:LISTEN -t >/dev/null; then
    kill -TERM "$pid"
  fi
fi
