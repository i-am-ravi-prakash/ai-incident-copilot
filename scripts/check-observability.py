#!/usr/bin/env python3
"""Check the authenticated dashboard and find a fresh multi-service Jaeger trace."""
from http.cookiejar import CookieJar
from pathlib import Path
from urllib.parse import urlencode
from urllib.request import build_opener, HTTPCookieProcessor, urlopen
import json
import os
import re
import time

env = dict(line.split("=", 1) for line in Path(".env").read_text().splitlines()
           if "=" in line and not line.startswith("#"))


def setting(name, default=""):
    return os.getenv(name) or env.get(name, default)


base = "http://127.0.0.1:" + setting("COPILOT_PORT", "8080")
session = build_opener(HTTPCookieProcessor(CookieJar()))
dashboard = base + "/ui/observability"
with session.open(dashboard, timeout=15) as response:
    if not response.url.endswith("/login"):
        raise SystemExit("Expected protected dashboard")
    login = response.read().decode()
csrf = re.search(r'name="_csrf"[^>]*value="([^"]+)"', login)
if not csrf:
    raise SystemExit("Missing login CSRF token")
body = urlencode({"username": "viewer", "password": setting("UI_VIEWER_PASSWORD"),
                  "_csrf": csrf.group(1)}).encode()
with session.open(base + "/login", body, timeout=15):
    pass
with session.open(dashboard, timeout=15) as response:
    html = response.read().decode()
    if "Investigation health" not in html or "ops_" not in html:
        raise SystemExit("Missing recorded operations on dashboard")
print("Viewer dashboard rendered with operational steps")
jaeger = "http://127.0.0.1:" + setting("JAEGER_PORT", "16686")
expected = {"incident-copilot-app", "ops-mcp-server", "payment-simulator"}
for attempt in range(12):
    with urlopen(jaeger + "/api/traces?service=incident-copilot-app&lookback=5m&limit=100", timeout=10) as r:
        for trace in json.load(r)["data"] or []:
            services = {p["serviceName"] for p in trace["processes"].values()}
            if expected <= services:
                print("Cross-service trace", jaeger + "/trace/" + trace["traceID"])
                raise SystemExit(0)
    time.sleep(2)
raise SystemExit("No recent trace spanning all three services")
