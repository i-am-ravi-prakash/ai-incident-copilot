#!/usr/bin/env bash
# Requires a running Compose ollama service with both models pulled.
set -euo pipefail
cd "$(dirname "$0")/.."
export OLLAMA_CHAT_MODEL=${OLLAMA_CHAT_MODEL:-qwen2.5:7b}
export OLLAMA_EMBEDDING_MODEL=nomic-embed-text:v1.5
export OLLAMA_BASE_URL=http://ollama:11434
export OPENAI_API_KEY=
endpoint=$(docker compose --profile ollama port ollama 11434)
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
body = json.dumps({"model": embed, "input": "search_query: payment timeouts"}).encode()
with urlopen(base + "embed", body, timeout=120) as r:
    vector = json.load(r)["embeddings"][0]
if len(vector) != 768 or not all(map(math.isfinite, vector)) or not any(vector):
    sys.exit("Invalid embedding")
print(models[embed])
PY
)
export EMBEDDING_MODEL_DIGEST
./scripts/dev-up.sh --mode live --provider ollama
python3 scripts/seed-knowledge.py
./scripts/smoke.sh --mode live
