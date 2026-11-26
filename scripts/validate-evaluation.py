#!/usr/bin/env python3
"""Validate the frozen replay inputs and separately held labels."""
import json
from pathlib import Path

root = Path(__file__).resolve().parent.parent / "evaluation"
cases = {path.stem: json.loads(path.read_text()) for path in (root / "cases").glob("*.json")}
labels = {path.stem: json.loads(path.read_text()) for path in (root / "ground-truth").glob("*.json")}
assert len(cases) == 40 and cases.keys() == labels.keys()
assert len({case["question"] for case in cases.values()}) == 40
assert len({json.dumps(case["telemetry"], sort_keys=True) for case in cases.values()}) == 40
for key, case in cases.items():
    assert case["id"] == key == labels[key]["id"]
    assert set(case) == {"id", "version", "question", "service", "environment", "evidenceOrigin", "telemetry"}
    assert case["evidenceOrigin"] == "REPLAY_EVIDENCE"
    assert case["service"] == "payment-service" and case["environment"] == "local"
    assert all(name.startswith("ops_") for name in case["telemetry"])
    assert set(labels[key]["allowedActions"]) <= {"RESTORE_DB_POOL", "RESTORE_GATEWAY"}
print(f"Validated {len(cases)} distinct replay cases and {len(labels)} separate labels")
