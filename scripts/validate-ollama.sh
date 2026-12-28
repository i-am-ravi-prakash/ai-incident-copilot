#!/usr/bin/env bash
# Validate a running Compose or native Ollama service with both models pulled.
set -euo pipefail
cd "$(dirname "$0")/.."
export OLLAMA_CHAT_MODEL=${OLLAMA_CHAT_MODEL:-qwen2.5:7b}
export OLLAMA_EMBEDDING_MODEL=nomic-embed-text:v1.5
export OPENAI_API_KEY=
if [[ ${1:-} == --native ]]; then
    endpoint="127.0.0.1:${OLLAMA_PORT:-11435}"
    export OLLAMA_BASE_URL="http://host.docker.internal:${OLLAMA_PORT:-11435}"
else
    export OLLAMA_BASE_URL=http://ollama:11434
    endpoint=$(docker compose --profile ollama port ollama 11434)
fi
EMBEDDING_MODEL_DIGEST=$(python3 - "$endpoint" <<'PY'
import json, math, os, sys
from urllib.request import urlopen
base = "http://" + sys.argv[1] + "/api/"
with urlopen(base + "tags", timeout=10) as r:
    models = {m["name"]: m["digest"] for m in json.load(r)["models"]}
embed, chat = os.environ["OLLAMA_EMBEDDING_MODEL"], os.environ["OLLAMA_CHAT_MODEL"]
for model in (embed, chat):
    if model not in models:
        sys.exit("Missing Ollama model " + model)
    print(model, models[model], file=sys.stderr)
body = json.dumps({"model": embed, "input": "search_query: request timeouts"}).encode()
with urlopen(base + "embed", body, timeout=120) as r:
    vector = json.load(r)["embeddings"][0]
if len(vector) != 768 or not all(map(math.isfinite, vector)) or not any(vector):
    sys.exit("Invalid embedding")
print(models[embed])
PY
)
export EMBEDDING_MODEL_DIGEST
./scripts/dev-up.sh --mode live --provider ollama
if [[ -n "${SERVICE_REGISTRY:-}" ]] || grep -qE "^SERVICE_REGISTRY=.+" .env; then
    echo "Custom registry configured. Submit an incident for a registered service."
    exit 0
fi
python3 scripts/seed-knowledge.py
./scripts/smoke.sh --mode live
