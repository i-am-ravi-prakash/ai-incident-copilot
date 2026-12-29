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
args = parser.parse_args()
config = {}
if Path(".env").exists():
    config = dict(line.split("=", 1) for line in Path(".env").read_text().splitlines()
                  if line and not line.startswith("#") and "=" in line)


def setting(name, default=None):
    return os.environ.get(name) or config.get(name) or default


copilot = setting("COPILOT_URL", "http://127.0.0.1:" + setting("COPILOT_PORT", "8080"))
mcp = setting("OPS_MCP_URL", "http://127.0.0.1:" + setting("OPS_PORT", "8081"))
operator = setting("API_OPERATOR_TOKEN")
viewer = setting("API_VIEWER_TOKEN")
if not all((operator,viewer)):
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



def expect_denied(base, path, status, token=None, payload=None):
    try:
        call(base, path, token, payload)
    except HTTPError as error:
        if error.code == status:
            return
        raise
    raise RuntimeError(f"Request unexpectedly succeeded for {path}")


def delivered(accepted):
    def lookup():
        try:
            return call(copilot, "/api/v1/events/" + accepted[0]["eventId"], viewer)
        except HTTPError as error:
            if error.code != 404:
                raise
    return await_result(lookup, bool, "Kafka event delivery")


def create(question, start=None):
    end = datetime.now(timezone.utc)
    key = str(uuid4())
    request = {"source": "manual", "sourceEventId": key, "service": "catalog", "environment": "local",
               "severity": "HIGH", "summary": question, "question": question,
               "windowStart": (start or end - timedelta(seconds=90)).isoformat(), "windowEnd": end.isoformat()}
    accepted = call(copilot, "/api/v1/incidents", operator, request, key)
    assert call(copilot, "/api/v1/incidents", operator, request, key) == accepted
    return accepted["investigationId"]


def investigate(question, start=None):
    if args.mode == "live":
        alert = {"id":str(uuid4()), "timestamp":int(time.time()), "title":question,
                 "service":"catalog","environment":"local","severity":"P1"}
        run = delivered(call(mcp,"/api/v1/hooks/generic",setting("WEBHOOK_TOKEN"),alert))["investigationId"]
    else:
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
        assert any(row["source"]=="code_read" and "Catalog.java" in row["excerpt"] for row in evidence)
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
    for endpoint in (copilot, mcp):
        assert call(endpoint, "/actuator/health")["status"] == "UP"
    expect_denied(copilot, "/api/v1/status", 401)
    expect_denied(copilot, "/api/v1/incidents", 403, viewer, {})
    expect_denied(mcp, "/mcp", 401, payload={})
    status = call(copilot, "/api/v1/status", viewer)
    assert status["executionMode"] == args.mode
    if args.mode == "demo":
        token = setting("WEBHOOK_TOKEN")
        alert = {"id":str(uuid4()),"timestamp":int(time.time()),"title":"Catalog error",
                 "service":"catalog","environment":"local","severity":"P1"}
        seen = set()
        for provider in ("datadog","generic"):
            endpoint = "/api/v1/hooks/" + provider
            accepted = call(mcp, endpoint, token, alert)
            assert accepted == call(mcp, endpoint, token, alert)
            seen.add(delivered(accepted)["incidentId"])
            expect_denied(mcp, endpoint, 409, token, dict(alert, title="Different content"))
            expect_denied(mcp, endpoint, 400, token, dict(alert, service="unregistered"))
            path = "/api/v1/investigations/" + delivered(accepted)["investigationId"]
            result = await_result(lambda: call(copilot, path, viewer),
                                  lambda row: row["state"] not in ("QUEUED","RUNNING"), provider)
            assert result["state"] == "ANALYSIS_COMPLETE"
        assert len(seen) == 2
        print("Datadog and generic webhook replay, conflicts and scope checks passed")
    current, report = investigate("Investigate catalog errors. Call ops_search_logs with no arguments first. Cite the returned evidence UUID.")
    if args.mode == "live":
        assert current["model_turns"] > 0
    else:
        assert current["state"] == "ANALYSIS_COMPLETE" and report["recommendedActions"]
        data = {"alerts":[{"status":"firing","fingerprint":str(uuid4()),"startsAt":datetime.now(timezone.utc).isoformat(),
                  "labels":{"service":"notifications","environment":"staging","alertname":"Delivery delays"}}]}
        token = setting("WEBHOOK_TOKEN")
        accepted = call(mcp,"/api/v1/hooks/grafana",token,data)
        assert accepted == call(mcp,"/api/v1/hooks/grafana",token,data)
        path = "/api/v1/investigations/"+delivered(accepted)["investigationId"]
        result = await_result(lambda:call(copilot,path,viewer),lambda v:v["state"] not in ("RUNNING","QUEUED"),"Grafana")
        assert result["state"] == "ANALYSIS_COMPLETE"
        evidence=call(copilot,path+"/evidence",viewer)
        assert any(row["source"]=="code_read" and "Sender.java" in row["excerpt"] for row in evidence)
        assert all("Catalog.java" not in row["excerpt"] for row in evidence)
        expect_denied(mcp,"/api/v1/hooks/generic",400,token,{"id":"bad"})
        expect_denied(mcp,"/api/v1/hooks/grafana",401,viewer,data)
        print("Grafana batch and source isolation passed",delivered(accepted)["incidentId"])
    print("Local smoke checks passed.")
