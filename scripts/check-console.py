#!/usr/bin/env python3
"""Read-only checks for the local example registry after demo.sh."""
from http.cookiejar import CookieJar
from pathlib import Path
from urllib.parse import urlencode
from urllib.request import build_opener, HTTPCookieProcessor
import os
import re

config = dict(line.split("=", 1) for line in Path(".env").read_text().splitlines()
              if "=" in line and not line.startswith("#"))
base = "http://127.0.0.1:" + (os.getenv("COPILOT_PORT") or config.get("COPILOT_PORT","8080"))
session = build_opener(HTTPCookieProcessor(CookieJar()))

def fetch(path, data=None):
    with session.open(base+path, data, timeout=15) as response:
        return response.read().decode()

login = fetch("/login")
csrf = re.search(r'name="_csrf"[^>]*value="([^"]+)"',login).group(1)
fetch("/login",urlencode({"username":"operator","password":config["UI_OPERATOR_PASSWORD"],"_csrf":csrf}).encode())
page = fetch("/ui/incidents")
assert "catalog/local" in page and "notifications/staging" in page
for scope in ("catalog / local","notifications / staging"):
    rows = re.findall(r"<li>(.*?)</li>",page,re.S)
    row = next(r for r in rows if scope in r and "ANALYSIS_COMPLETE" in r)
    link = re.search(r'href="(/ui/incidents/[0-9a-f-]{36})"',row).group(1)
    report = fetch(link)
    assert "code_read" in report and "REPLAY_EVIDENCE" in report and "advisory only" in report
assert "Knowledge" in fetch("/ui/knowledge")
assert "ops_search_logs" in fetch("/ui/observability")
assert "evaluation" in fetch("/ui/evaluations").lower()
print("Authenticated console, both reports, evidence, knowledge, observability and evaluation pages passed")
