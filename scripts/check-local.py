#!/usr/bin/env python3
"""Exercise a running local stack without displaying credentials."""
import argparse
from datetime import datetime, timedelta, timezone
import json
import os
from pathlib import Path
import time
from urllib.request import Request, urlopen
from urllib.error import HTTPError
from uuid import uuid4

parser = argparse.ArgumentParser()
subcommands = parser.add_subparsers(dest="command", required=True)
smoke = subcommands.add_parser("smoke")
smoke.add_argument("--mode", choices=("demo", "live"), required=True)
demo = subcommands.add_parser("demo")
demo.add_argument("--scenario", choices=("db-pool", "downstream-timeout", "poison-message"), required=True)
args = parser.parse_args()
config = {}
if Path(".env").exists():
    config = dict(line.split("=", 1) for line in Path(".env").read_text().splitlines()
                  if line and not line.startswith("#") and "=" in line)


def setting(name, default=None):
    return os.environ.get(name) or config.get(name) or default


copilot = setting("COPILOT_URL", "http://127.0.0.1:" + setting("COPILOT_PORT", "8080"))
simulator = setting("SIMULATOR_URL", "http://127.0.0.1:" + setting("SIMULATOR_PORT", "8082"))
mcp = setting("OPS_MCP_URL", "http://127.0.0.1:" + setting("OPS_PORT", "8081"))
operator = setting("API_OPERATOR_TOKEN")
viewer = setting("API_VIEWER_TOKEN")
controller = setting("SIMULATOR_CONTROL_TOKEN")
telemetry = setting("SIMULATOR_TELEMETRY_TOKEN")
if not all((operator, viewer, controller, telemetry)):
    parser.error("generate .env with scripts/setup.sh before running local checks")


def call(base, path, token=None, payload=None, key=None):
    headers = {"Accept": "application/json"}
    if token:
        headers["Authorization"] = f"Bearer {token}"
    if key:
        headers["Idempotency-Key"] = key
    if payload is not None:
        headers["Content-Type"] = "application/json"
    req = Request(base + path, headers=headers,
                  data=None if payload is None else json.dumps(payload).encode())
    with urlopen(req, timeout=60 if args.command == "smoke" and args.mode == "live" else 15) as response:
        body = response.read()
        return json.loads(body) if body else {}


def await_result(fetch, condition, description, seconds=90):
    deadline = time.monotonic() + seconds
    while time.monotonic() < deadline:
        result = fetch()
        if condition(result):
            return result
        time.sleep(1)
    raise RuntimeError(f"Timed out waiting for {description}")



def start_load(count, interval_ms):
    def submit():
        try:
            return call(simulator, "/internal/v1/control/load", controller,
                        {"count": count, "intervalMs": interval_ms})
        except HTTPError as error:
            if error.code == 429:
                return {}
            raise

    return await_result(submit, lambda result: "batchId" in result, "a load-generator slot", 60)

def expect_denied(base, path, status, token=None, payload=None):
    try:
        call(base, path, token, payload)
    except HTTPError as error:
        if error.code == status:
            return
        raise
    raise RuntimeError(f"Request unexpectedly succeeded for {path}")


def create(question, start=None):
    end = datetime.now(timezone.utc)
    key = str(uuid4())
    request = {"source": "manual", "sourceEventId": key, "service": "payment-service", "environment": "local",
               "severity": "HIGH", "summary": question, "question": question,
               "windowStart": (start or end - timedelta(seconds=90)).isoformat(), "windowEnd": end.isoformat()}
    accepted = call(copilot, "/api/v1/incidents", operator, request, key)
    assert call(copilot, "/api/v1/incidents", operator, request, key) == accepted
    return accepted["investigationId"]


def investigate(question, start=None):
    run = create(question, start)
    path = "/api/v1/investigations/" + run
    current = await_result(lambda: call(copilot, path, viewer),
                           lambda row: row["state"] not in ("QUEUED", "RUNNING"),
                           "investigation", 650 if args.command == "smoke" and args.mode == "live" else 120)
    if current["error_code"]:
        raise RuntimeError(f"Investigation {run} failed: {current['error_code']} "
                           f"after {current['model_turns']} model turns and {current['tool_calls']} tool calls")
    report = call(copilot, path + "/report", viewer)
    evidence = call(copilot, path + "/evidence", viewer)
    if current["execution_mode"] == "live":
        print(f"Live run {run}: {current['chat_model']}, {current['model_turns']} turns, "
              f"{len(evidence)} evidence items, {current['state']}")
        if current["model_turns"] < 2 or not report["observations"]:
            raise RuntimeError("No evidence-backed live report after native tool use")
        operational = {item["id"] for item in evidence if item["source"].startswith("ops_")}
        if not any(operational.intersection(obs["evidenceIds"]) for obs in report["observations"]):
            raise RuntimeError("Live observations did not cite operational evidence")
    captured_ids = {row["id"] for row in evidence}
    for observation in report["observations"]:
        assert set(observation["evidenceIds"]) <= captured_ids
    assert any(row["source"].startswith("ops_") for row in evidence), "No operational evidence captured via MCP"
    print(f"Investigation {run} · {current['execution_mode']} · {current['state']}")
    return current, report


if args.command == "smoke":
    for endpoint in (copilot, mcp, simulator):
        assert call(endpoint, "/actuator/health")["status"] == "UP"
    expect_denied(copilot, "/api/v1/status", 401)
    expect_denied(copilot, "/api/v1/incidents", 403, viewer, {})
    expect_denied(mcp, "/mcp", 401, payload={})
    status = call(copilot, "/api/v1/status", viewer)
    assert status["executionMode"] == args.mode
    current, report = investigate("Check current payment processing health and identify any missing data")
    if args.mode == "live":
        assert current["model_turns"] > 0
    print("Local smoke checks passed.")
else:
    scenario = args.scenario
    call(simulator, "/internal/v1/control/scenarios", controller, {"name": "healthy"})
    start_load(24, 75)
    await_result(lambda: call(simulator, "/internal/v1/telemetry/lag", telemetry),
                 lambda row: len(row["values"]) == 3 and all(item["lag"] == 0 for item in row["values"]),
                 "healthy committed offsets", 45)
    started = datetime.now(timezone.utc) - timedelta(seconds=2)
    call(simulator, "/internal/v1/control/scenarios", controller, {"name": scenario})
    if scenario != "poison-message":
        start_load(120, 175)
    expected = {"db-pool": "DB_CONNECTION_ACQUIRE_TIMEOUT", "downstream-timeout": "GATEWAY_TIMEOUT",
                "poison-message": "PAYMENT_DEAD_LETTERED"}[scenario]
    await_result(lambda: call(simulator, "/internal/v1/telemetry/logs", telemetry),
                 lambda row: any(item["code"] == expected and datetime.fromisoformat(item["observed_at"]) >= started
                                 for item in row["values"]), "measured fault evidence")
    current, report = investigate("Investigate the payment processing errors and propose a supported recovery", started)
    if scenario == "poison-message":
        assert current["state"] == "ESCALATED" and not report["recommendedActions"]
        print("Measured invalid event escalated for review.")
    else:
        assert current["state"] == "WAITING_APPROVAL", (current["state"], current["investigationId"] if "investigationId" in current else current["id"])
        action = "/api/v1/actions/" + current["proposal_id"]
        call(copilot, action + "/approve", operator, {"version": 1, "reason": "Reviewed local simulator evidence"}, str(uuid4()))
        operation = call(copilot, action + "/execute", operator, {"version": 1}, str(uuid4()))["operationId"]
        start_load(120, 150)
        result = await_result(lambda: call(copilot, "/api/v1/action-executions/" + operation, viewer),
                              lambda row: row["phase"] in ("RESOLVED", "ESCALATED"), "recovery verification", 200)
        assert result["phase"] == "RESOLVED", result["failure_code"]
        print(f"Operation {operation} verified against fresh measurements.")
