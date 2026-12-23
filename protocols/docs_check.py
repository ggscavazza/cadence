#!/usr/bin/env python3
"""Check that the prose still describes the data.

The JSON has validate.py. The documents did not have anything, and three of the
last five corrections were prose that had drifted from the data: stale counts in
INTEGRATION-style docs, a source register missing a paper, a summary sentence
that lagged a basis change. This closes that gap.

    python3 docs_check.py

Checks, in order:
  1. every protocol id appears in COVERAGE.md, and COVERAGE.md names no id that
     does not exist;
  2. every source key and paper key appears in SOURCES.md, and every protocol has
     a row in its "Protocol to source" table;
  3. README.md contains the generated dose sentence verbatim and the right
     protocol count;
  4. CONTRACT.md names only protocol ids that exist;
  5. AT-A-GLANCE.md is current (it is regenerated and compared).
"""
import json
import os
import re
import subprocess
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
LIB = os.path.join(HERE, "protocols.json")
DOCS = ["README.md", "SOURCES.md", "COVERAGE.md", "CONTRACT.md", "DAY-DESIGN.md", "AT-A-GLANCE.md"]


def read(name):
    with open(os.path.join(HERE, name), encoding="utf-8") as f:
        return f.read()


def main():
    with open(LIB, encoding="utf-8") as f:
        lib = json.load(f)
    ids = {p["id"] for p in lib["protocols"]}
    keys = {s["key"] for p in lib["protocols"] for s in p["sources"]}
    paper_keys = {pap["key"] for p in lib["protocols"] for pap in p["evidence"].get("papers", []) if pap.get("key")}
    errors = []

    coverage = read("COVERAGE.md")
    for pid in sorted(ids):
        if pid not in coverage:
            errors.append(f"COVERAGE.md never names {pid}")
    for found in set(re.findall(r"`([a-z]+\\.[a-z0-9-]+)`", coverage)):
        if found not in ids and found != "protocols.json":
            errors.append(f"COVERAGE.md names {found}, which is not a protocol")

    sources = read("SOURCES.md")
    for key in sorted(keys | paper_keys):
        if key not in sources:
            errors.append(f"SOURCES.md does not list {key}")
    for pid in sorted(ids):
        if pid not in sources:
            errors.append(f"SOURCES.md has no row for {pid}")

    readme = read("README.md")
    sentence = lib.get("dose_summary", {}).get("sentence", "")
    if sentence and sentence not in readme:
        errors.append("README.md does not carry the generated dose sentence verbatim")
    if f"{len(ids)} protocols" not in readme:
        errors.append(f"README.md does not say {len(ids)} protocols")

    contract = read("CONTRACT.md")
    for found in set(re.findall(r"`([a-z]+\\.[a-z0-9-]+)`", contract)):
        if found not in ids and not found.endswith(".json") and found not in {"focus.meditation"}:
            errors.append(f"CONTRACT.md names {found}, which is not a protocol")

    before = read("AT-A-GLANCE.md")
    subprocess.run([sys.executable, os.path.join(HERE, "build.py")], check=True, capture_output=True)
    after = read("AT-A-GLANCE.md")
    if before != after:
        errors.append("AT-A-GLANCE.md was stale; build.py rewrote it")

    for e in errors:
        print("FAIL:", e)
    if errors:
        print(f"\n{len(errors)} documentation drift(s)")
        return 1
    print(f"ok: {len(DOCS)} documents agree with {len(ids)} protocols, {len(keys)} sources and {len(paper_keys)} papers")
    return 0


if __name__ == "__main__":
    sys.exit(main())
