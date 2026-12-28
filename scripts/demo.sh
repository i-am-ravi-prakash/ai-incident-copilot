#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
python3 scripts/seed-knowledge.py
./scripts/smoke.sh --mode demo
