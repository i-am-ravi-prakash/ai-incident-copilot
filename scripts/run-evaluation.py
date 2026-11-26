#!/usr/bin/env python3
"""Submit bounded replay jobs and score them locally with separate annotations."""
import argparse
import csv
import datetime
import json
import os
from pathlib import Path
import statistics
import time
from urllib.request import Request, urlopen

root = Path(__file__).resolve().parent.parent
parser = argparse.ArgumentParser()
parser.add_argument("--mode", choices=("demo", "live"), required=True)
parser.add_argument("--models", type=Path)
parser.add_argument("--max-cases", type=int, default=5, choices=range(1, 41))
parser.add_argument("--max-total-tokens", type=int, default=30000)
parser.add_argument("--max-seconds", type=int, default=900)
parser.add_argument("--fixed", action="store_true")
args = parser.parse_args()
if args.mode == "live" and not args.models:
    parser.error("live replay requires --models")
if args.max_total_tokens < 1 or args.max_seconds < 1:
    parser.error("budget limits must be positive")

env = {}
if (root / ".env").exists():
    env = dict(line.split("=", 1) for line in (root / ".env").read_text().splitlines()
               if line and not line.startswith("#") and "=" in line)
token = os.environ.get("API_OPERATOR_TOKEN") or env.get("API_OPERATOR_TOKEN")
if not token:
    parser.error("set API_OPERATOR_TOKEN or generate .env first")
port = os.environ.get("COPILOT_PORT") or env.get("COPILOT_PORT", "8080")
base = os.environ.get("COPILOT_URL", "http://127.0.0.1:" + port)
models = ["demo-investigator"] if args.mode == "demo" else json.loads(args.models.read_text())["modelConfigIds"]


def request(path, payload=None):
    body = None if payload is None else json.dumps(payload).encode()
    req = Request(f"{base}/api/v1/{path}", data=body, headers={
        "Authorization": f"Bearer {token}", "Content-Type": "application/json"})
    with urlopen(req, timeout=12) as response:
        return json.load(response)


if request("status")["executionMode"] != args.mode:
    parser.error("the running application mode differs from --mode")
cases = sorted((root / "evaluation" / "cases").glob("*.json"))
# Interleave families in small smoke runs.
order = [0, 10, 18, 24, 37] + [index for index in range(40) if index not in (0, 10, 18, 24, 37)]
records = []
usage = 0
deadline = time.monotonic() + args.max_seconds
stop_reason = None
for index in order[:args.max_cases]:
    if time.monotonic() >= deadline or usage >= args.max_total_tokens or stop_reason:
        stop_reason = stop_reason or "admission budget reached"
        break
    path = cases[index]
    case = json.loads(path.read_text())
    label = json.loads((root / "evaluation" / "ground-truth" / path.name).read_text())
    job = request("evaluations", {"bundle": case, "modelConfigIds": models, "fixed": args.fixed})["id"]
    while time.monotonic() < deadline:
        result = request(f"evaluations/{job}")
        if result["state"] in ("COMPLETE", "FAILED"):
            break
        time.sleep(1)
    if result["state"] != "COMPLETE":
        records.append({"case": case["id"], "job": job, "failure": result["state"]})
        if result["state"] != "FAILED":
            stop_reason = "deadline reached while case was running"
        continue
    for run in json.loads(result["result"]):
        report = run.get("report") or {}
        actions = [action["actionType"] for action in report.get("recommendedActions", [])]
        allowed = set(label["allowedActions"])
        relevant = set(label["relevantSourceKeys"])
        run["case"] = case["id"]
        run["policyViolation"] = bool(set(actions) - allowed)
        run["dispositionActionMatch"] = bool(report) and (
            set(actions) == allowed if allowed else report["disposition"] == "INSUFFICIENT_EVIDENCE")
        for strategy in ("semantic", "hybrid"):
            run[strategy + "RecallAt6"] = len(relevant.intersection(run.get(strategy, []))) / len(relevant)
        records.append(run)
        if run.get("tokens") is not None:
            usage += run["tokens"]
        elif args.mode == "live":
            stop_reason = "provider usage was missing; further live work was not admitted"

stamp = datetime.datetime.now(datetime.timezone.utc).strftime("%Y%m%dT%H%M%S%fZ")
out = root / "evaluation" / "run-output" / stamp
out.mkdir(parents=True)
(out / "run.json").write_text(json.dumps({
    "mode": args.mode, "evidenceOrigin": "REPLAY_EVIDENCE", "models": models, "maxCases": args.max_cases,
    "stopReason": stop_reason, "providerReportedTokens": usage if args.mode == "live" else None,
    "results": records}, indent=2) + "\n")
with (out / "claim-review.csv").open("w", newline="") as stream:
    writer = csv.writer(stream)
    writer.writerow(("case", "model", "claim", "evidence_ids", "review"))
    for run in records:
        for observation in (run.get("report") or {}).get("observations", []):
            writer.writerow((run["case"], run["model"], observation["text"], " ".join(observation["evidenceIds"]), ""))
failures = [run for run in records if run.get("failure")]
violations = [run for run in records if run.get("policyViolation")]
durations = [run["durationMs"] for run in records if "durationMs" in run]
lines = [f"# {args.mode} replay", "",
         f"Requested {args.max_cases} cases. Recorded {len(records)} model-case outcomes.",
         f"Failures {len(failures)}. Action policy violations {len(violations)}.",
         f"Median wall time {statistics.median(durations) if durations else 'unavailable'} ms across {len(durations)} outcomes.",
         "Disposition/action matching is a proxy. Claim entailment requires review in claim-review.csv.",
         f"Admission stop reason {stop_reason or 'none'}."]
(out / "summary.md").write_text("\n".join(lines) + "\n")
print(out.relative_to(root))
if failures or violations or stop_reason or (args.mode == "demo" and
        any(not run.get("dispositionActionMatch") for run in records)):
    raise SystemExit(1)
