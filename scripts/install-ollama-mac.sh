#!/usr/bin/env bash
# Install the tested CLI in this checkout only. No sudo or shell profile changes.
set -euo pipefail
cd "$(dirname "$0")/.."
[[ $(uname -s) == Darwin && $(uname -m) == arm64 ]] || { echo "Requires Apple Silicon macOS." >&2; exit 1; }
mkdir -p .local
dest=.local/ollama-0.13.5
[[ ! -e "$dest" ]] || { echo "$dest already exists" >&2; exit 1; }
tmp=$(mktemp -d .local/ollama-download.XXXXXX)
curl --proto '=https' --proto-redir '=https' --retry 2 -fSL \
  https://github.com/ollama/ollama/releases/download/v0.13.5/ollama-darwin.tgz -o "$tmp/ollama.tgz"
echo "f1e8e3dfc9e99eedd31db7c6118a130a12f861f0c0a88d8f7b219dc48328bcc7  $tmp/ollama.tgz" | shasum -a 256 -c -
tar -xzf "$tmp/ollama.tgz" -C "$tmp"
test -x "$tmp/ollama"
mv "$tmp" "$dest"
