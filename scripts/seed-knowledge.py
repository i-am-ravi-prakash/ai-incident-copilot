#!/usr/bin/env python3
"""Queue the reviewed seed files using the local operator API."""
import json
from hashlib import sha256
import os
import time
from pathlib import Path
from urllib.request import Request, urlopen

root = Path(__file__).resolve().parent.parent
seed = root / "knowledge"
config = dict(line.strip().split("=", 1) for line in (root / ".env").read_text().splitlines()
              if line.strip() and not line.startswith("#") and "=" in line)
token = os.environ.get("API_OPERATOR_TOKEN") or config["API_OPERATOR_TOKEN"]
port = os.environ.get("COPILOT_PORT") or config.get("COPILOT_PORT", "8080")
base = os.environ.get("COPILOT_URL", "http://127.0.0.1:" + port)
status_request = Request(f"{base}/api/v1/status", headers={"Authorization": f"Bearer {token}"})
with urlopen(status_request, timeout=10) as response:
    mode = json.load(response)["executionMode"]
digest = (os.environ.get("EMBEDDING_MODEL_DIGEST") or config.get("EMBEDDING_MODEL_DIGEST", "")) if mode == "live" else ""
jobs = {}
for kind, paths in (("RUNBOOK", sorted((seed / "runbooks").glob("*.md"))),
                    ("PAST_INCIDENT", sorted((seed / "past-incidents").glob("*.md"))),
                    ("TOPOLOGY", [seed / "topology.md"])):
    for path in paths:
        content = path.read_text(encoding="utf-8")
        source_key = f"{kind.lower().replace('_', '-')}-{path.stem}"
        body = json.dumps({"sourceKey": source_key, "kind": kind,
                           "title": content.splitlines()[0].removeprefix("# "), "content": content}).encode()
        request = Request(f"{base}/api/v1/knowledge/ingestions", data=body,
                          headers={"Content-Type": "application/json", "Authorization": f"Bearer {token}",
                                   "Idempotency-Key": f"seed-{mode}-{digest[:12]}-{sha256(body).hexdigest()}"})
        with urlopen(request, timeout=10) as response:
            jobs[source_key] = json.load(response)["jobId"]

deadline = time.monotonic() + (600 if mode == "live" else 180)
while jobs and time.monotonic() < deadline:
    for source, job in list(jobs.items()):
        request = Request(f"{base}/api/v1/knowledge/ingestions/{job}",
                          headers={"Authorization": f"Bearer {token}"})
        with urlopen(request, timeout=10) as response:
            state = json.load(response)["state"]
        if state == "FAILED":
            raise SystemExit(f"Ingestion failed for {source}, job {job}")
        if state == "COMPLETE":
            print(source, job)
            del jobs[source]
    if jobs:
        time.sleep(1)
if jobs:
    raise SystemExit(f"Timed out waiting for {len(jobs)} seed ingestion jobs")
