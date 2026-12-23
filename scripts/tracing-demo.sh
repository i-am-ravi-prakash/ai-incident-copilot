#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
./mvnw -N -B -ntp org.apache.maven.plugins:maven-dependency-plugin:3.8.1:copy \
  -Dartifact=io.opentelemetry.javaagent:opentelemetry-javaagent:2.15.0 -DoutputDirectory=.local
export COMPOSE_FILE=compose.yaml:compose.tracing.yaml
./scripts/dev-up.sh --mode demo
python3 scripts/seed-knowledge.py
./scripts/smoke.sh --mode demo
