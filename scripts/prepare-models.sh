#!/usr/bin/env bash
set -euo pipefail
if ! command -v ollama >/dev/null; then
  printf '%s\n' 'Install and start a local Ollama service before preparing models.' >&2
  exit 1
fi
ollama pull "${OLLAMA_CHAT_MODEL:-qwen2.5:7b}"
ollama pull nomic-embed-text:v1.5
ollama list
