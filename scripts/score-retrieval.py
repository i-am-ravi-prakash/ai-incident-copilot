#!/usr/bin/env python3
"""Compare retrieval using only visible questions. Read labels after retrieval."""
import json
from pathlib import Path
from statistics import mean, median
from time import monotonic
from urllib.request import Request, urlopen
import os

root = Path(__file__).resolve().parents[1]
config = dict(line.split("=", 1) for line in (root / ".env").read_text().splitlines()
              if "=" in line and not line.startswith("#"))
port = os.getenv("COPILOT_PORT") or config.get("COPILOT_PORT", "8080")
token = os.getenv("API_VIEWER_TOKEN") or config["API_VIEWER_TOKEN"]


def request(path, body=None):
    req = Request("http://127.0.0.1:" + port + "/api/v1/" + path, data=body,
                  headers={"Authorization": "Bearer " + token, "Content-Type": "application/json"})
    with urlopen(req, timeout=90) as response:
        return json.load(response)


print("Mode", request("status")["executionMode"])
scores = {name: [] for name in ("SEMANTIC", "LEXICAL", "STRICT_HYBRID", "HYBRID")}
for path in sorted((root / "evaluation/cases").glob("*.json")):
    case = json.loads(path.read_text())
    question = case["question"]
    results = {}
    for strategy in scores:
        start = monotonic()
        hits = request("knowledge/search", json.dumps({"service":case["service"],"environment":case["environment"],"strategy": strategy, "query": question}).encode())
        results[strategy] = ([hit["sourceKey"] for hit in hits], 1000 * (monotonic() - start))
    label = json.loads((root / "evaluation/ground-truth" / path.name).read_text())
    relevant = set(label["relevantSourceKeys"])
    if not relevant:
        continue
    for strategy, (keys, ms) in results.items():
        first = next((1 / i for i, key in enumerate(keys, 1) if key in relevant), 0)
        scores[strategy].append((len(relevant.intersection(keys[:3])) / len(relevant),
                                 len(relevant.intersection(keys[:6])) / len(relevant), first, ms))
for strategy, rows in scores.items():
    r3, r6, rr, latency = zip(*rows)
    print(f"{strategy} n={len(rows)} Recall@3={mean(r3):.3f} Recall@6={mean(r6):.3f} "
          f"MRR@6={mean(rr):.3f} median_ms={median(latency):.1f}")
