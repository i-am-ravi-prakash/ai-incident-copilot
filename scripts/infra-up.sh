#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
docker info --format '{{.ServerVersion}}' >/dev/null
./scripts/setup.sh
docker compose up -d --wait --wait-timeout 120 postgres kafka
