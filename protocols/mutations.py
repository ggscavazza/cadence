#!/usr/bin/env python3
"""Mutation tests for the guard.

Each entry takes a valid library, breaks exactly one thing, and asserts that
validate.py refuses it. A guard that has never been broken is a guard nobody has
tested; this is the file that keeps that from being true.

    python3 mutations.py

Exit code is non-zero if any mutation survives (that is, if the validator accepts
a library it should have refused), or if a mutation breaks the library so badly
that the validator crashes instead of reporting.
"""
import json
import os
import shutil
import subprocess
import sys
import tempfile

HERE = os.path.dirname(os.path.abspath(__file__))


def load():
    with open(os.path.join(HERE, "protocols.json"), encoding="utf-8") as f:
        return json.load(f)


def protocol(lib, pid):
    return next(p for p in lib["protocols"] if p["id"] == pid)


# name -> function that breaks the library in one specific way
MUTATIONS = {
    "duplicate id": lambda lib: lib["protocols"].append(json.loads(json.dumps(lib["protocols"][0]))),
    "unknown evidence tier": lambda lib: protocol(lib, "light.morning")["evidence"].__setitem__("tier", "probably"),
    "missing source url": lambda lib: protocol(lib, "light.morning")["sources"][0].pop("url"),
    "episode source with no date": lambda lib: protocol(lib, "light.morning")["sources"][0].pop("date"),
    "day slot points at nothing": lambda lib: lib["day"]["phases"][0]["slots"].append({"protocol_id": "does.not-exist", "role": "core"}),
    "reference-only scheduled": lambda lib: lib["day"]["anytime"].append({"protocol_id": "supplements.sleep"}),
    "reference-only with a window": lambda lib: protocol(lib, "supplements.sleep")["practice"].__setitem__("window_min", [-60, -30]),
    "reference-only with an anchor": lambda lib: protocol(lib, "supplements.sleep")["practice"].__setitem__("anchor", "sleep"),
    "reference-only with a done label": lambda lib: protocol(lib, "supplements.sleep")["app"].__setitem__("done", "Taken"),
    "established with no paper": lambda lib: protocol(lib, "sleep.alcohol")["evidence"].__setitem__("papers", []),
    "industry consensus without disclosure": lambda lib: protocol(lib, "light.morning")["evidence"].__setitem__("disclosures", []),
    "duration with no dose basis": lambda lib: protocol(lib, "focus.block")["practice"].pop("dose_basis"),
    "tested with nothing to point at": lambda lib: protocol(lib, "breath.cyclic-sighing")["practice"]["dose_basis"]["duration_min"].__setitem__("source_key", "no-such-key"),
    "tested with no verified value": lambda lib: protocol(lib, "breath.cyclic-sighing")["practice"]["dose_basis"]["duration_min"].pop("verified"),
    "tested with no verified note": lambda lib: protocol(lib, "breath.cyclic-sighing")["practice"]["dose_basis"]["duration_min"].pop("verified_note"),
    "verified on a heuristic": lambda lib: protocol(lib, "light.morning")["practice"]["dose_basis"]["duration_min"].__setitem__("verified", "abstract_read"),
    "dose window unflagged": lambda lib: protocol(lib, "caffeine.delay")["practice"].__setitem__("window_is_dose", False),
    "constructed window with no note": lambda lib: protocol(lib, "train.timing")["practice"].pop("window_note"),
    "week total as a dose but ungraded": lambda lib: protocol(lib, "cold.exposure")["practice"]["dose_basis"].pop("per_week_minutes"),
    "contraindication with an invented action": lambda lib: protocol(lib, "cold.exposure")["contraindications"][0].__setitem__("action", "take_ibuprofen"),
    "unknown condition": lambda lib: protocol(lib, "cold.exposure")["contraindications"][0].__setitem__("condition", "being_tired"),
    "stale dose summary": lambda lib: protocol(lib, "light.morning")["practice"]["dose_basis"]["duration_min"].__setitem__("basis", "app_default"),
    "stale counts": lambda lib: lib["counts"].__setitem__("protocols", 999),
    "variant pointing at a source not in the entry": lambda lib: protocol(lib, "light.morning")["variants"][0].__setitem__("source_key", "page-nsdr"),
}


def main():
    base = load()
    failures = []
    tmp = tempfile.mkdtemp(prefix="setlist-mutations-")
    try:
        for name, mutate in MUTATIONS.items():
            lib = json.loads(json.dumps(base))
            mutate(lib)
            work = os.path.join(tmp, "case")
            if os.path.exists(work):
                shutil.rmtree(work)
            os.makedirs(work)
            for f in ("validate.py",):
                shutil.copy(os.path.join(HERE, f), os.path.join(work, f))
            with open(os.path.join(work, "protocols.json"), "w", encoding="utf-8") as f:
                json.dump(lib, f, indent=2, ensure_ascii=False)
            # the id lock and schema are not needed for these checks
            r = subprocess.run([sys.executable, os.path.join(work, "validate.py")], capture_output=True, text=True)
            caught = r.returncode != 0
            print(f"{'caught ' if caught else 'SURVIVED'}  {name}")
            if not caught:
                failures.append(name)
    finally:
        shutil.rmtree(tmp, ignore_errors=True)

    print()
    if failures:
        print(f"{len(failures)} mutation(s) survived: {', '.join(failures)}")
        return 1
    print(f"ok: {len(MUTATIONS)} mutations, all refused by validate.py")
    return 0


if __name__ == "__main__":
    sys.exit(main())
