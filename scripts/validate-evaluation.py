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
    assert (case["service"],case["environment"]) in {("catalog","local"),("notifications","staging")}
    assert set(case["telemetry"]) <= {"ops_search_logs","code_search","code_read","code_changes"}
    assert labels[key]["disposition"] in {"ANALYSIS_COMPLETE","INSUFFICIENT_EVIDENCE"}
print(f"Validated {len(cases)} distinct replay cases and {len(labels)} separate labels")
