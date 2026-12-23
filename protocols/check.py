#!/usr/bin/env python3
"""Run every check in one command.

    python3 check.py

Order matters: build regenerates what is generated, validate checks the data,
docs_check checks that the prose still describes the data, then the two test
suites check the day and week behaviour. Exit code is non-zero if anything fails,
so this is the command CI should run.
"""
import subprocess
import sys
import os

HERE = os.path.dirname(os.path.abspath(__file__))
STEPS = [
    ("build", ["build.py"]),
    ("validate", ["validate.py"]),
    ("docs", ["docs_check.py"]),
    ("mutations", ["mutations.py"]),
    ("contract tests", ["test_contract.py"]),
    ("day tests", ["test_day.py"]),
    ("week tests", ["test_week.py"]),
    ("fixtures", ["fixtures.py", "--check"]),
    ("week fixtures", ["week_fixtures.py", "--check"]),
]


def main():
    failed = []
    for name, cmd in STEPS:
        print(f"== {name}", flush=True)
        r = subprocess.run([sys.executable, os.path.join(HERE, cmd[0])] + cmd[1:], cwd=HERE)
        if r.returncode != 0:
            failed.append(name)
    if failed:
        print("\nfailed: " + ", ".join(failed))
        return 1
    print("\nall checks passed")
    return 0


if __name__ == "__main__":
    sys.exit(main())
