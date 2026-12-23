#!/usr/bin/env python3
"""Validate the setlist protocol library.

Checks structure, the evidence scale, the day template's references, and the id
lock. Exit code 1 on any failure. Run from the directory holding protocols.json:

    python3 validate.py

Nothing here talks to the network; it reads the two JSON files beside it.
"""
import json
import sys
import os

HERE = os.path.dirname(os.path.abspath(__file__))
LIB = os.path.join(HERE, "protocols.json")
LOCK = os.path.join(HERE, "protocols.id-lock.json")

REQUIRED = [
    "id", "name", "category", "optionality", "one_liner", "what_it_is",
    "his_claim", "practice", "evidence", "sources", "safety", "if_missed",
    "app", "tags",
]
PRACTICE_KEYS = ["anchor", "window_min", "duration_min", "frequency", "details"]
ROLES = {"anchor", "core", "optional"}
OPTIONALITY = {"anchor", "core", "optional", "reference_only"}
KINDS = {"episode", "newsletter", "page", "paper", "book"}

errors = []
warnings = []


def err(msg):
    errors.append(msg)


def warn(msg):
    warnings.append(msg)


def load(path):
    with open(path, encoding="utf-8") as f:
        return json.load(f)


def main():
    lib = load(LIB)
    tiers = {t["id"] for t in lib["evidence_scale"]}
    anchors = set(lib["anchors"])
    ids = [p["id"] for p in lib["protocols"]]

    if len(ids) != len(set(ids)):
        seen, dupes = set(), set()
        for i in ids:
            (dupes if i in seen else seen).add(i)
        err(f"duplicate protocol ids: {sorted(dupes)}")

    by_id = {p["id"]: p for p in lib["protocols"]}
    paper_keys = {pap.get("key") for p in lib["protocols"] for pap in p.get("evidence", {}).get("papers", []) if pap.get("key")}
    key_meta = {}
    for p in lib["protocols"]:
        for s in p["sources"]:
            k = s.get("key")
            meta = (s.get("kind"), s.get("title"), s.get("date"), s.get("url"))
            if k in key_meta and key_meta[k] != meta:
                err(f"source key {k!r} is used for two different sources")
            key_meta[k] = meta

    for p in lib["protocols"]:
        pid = p.get("id", "<missing id>")
        for key in REQUIRED:
            if key not in p:
                err(f"{pid}: missing field {key}")
        if p.get("optionality") not in OPTIONALITY:
            err(f"{pid}: optionality {p.get('optionality')!r} not in {sorted(OPTIONALITY)}")
        practice = p.get("practice", {})
        for key in PRACTICE_KEYS:
            if key not in practice:
                err(f"{pid}: practice missing {key}")
        if p.get("optionality") == "reference_only":
            if practice.get("anchor") is not None:
                err(f"{pid}: reference_only must have a null anchor so no scheduler can place it")
            if practice.get("window_min") is not None:
                err(f"{pid}: reference_only must have a null window_min so no scheduler can prompt it")
            if practice.get("scheduled") is not False:
                err(f"{pid}: reference_only must set practice.scheduled to false")
            if p.get("app", {}).get("done"):
                err(f"{pid}: reference_only must not carry a done label; there is nothing to complete")
        else:
            if practice.get("anchor") not in anchors:
                err(f"{pid}: anchor {practice.get('anchor')!r} not declared in anchors")
            w = practice.get("window_min", [])
            if not (isinstance(w, list) and len(w) == 2 and w[0] <= w[1]):
                err(f"{pid}: window_min must be [start, end] with start <= end")
        # Dose grading: every field that carries a number needs a basis, and a
        # basis of "tested" needs something to point at.
        graded = practice.get("dose_basis") or {}
        basis_allowed = {"tested", "within_tested_range", "his_heuristic", "app_default"}
        dur = practice.get("duration_min") or [0, 0]
        has_duration = (dur[1] or 0) > 0 or bool(practice.get("duration_by_condition"))
        if has_duration and "duration_min" not in graded:
            err(f"{pid}: carries a duration but no dose_basis for duration_min")
        if not has_duration and "duration_min" in graded:
            err(f"{pid}: grades duration_min but carries no duration")
        window = practice.get("window_min")
        has_window = window is not None and window[0] != window[1]
        if practice.get("window_is_dose"):
            if "window_min" not in graded:
                err(f"{pid}: window_is_dose is set but window_min is ungraded")
        elif has_window:
            if not practice.get("window_note"):
                err(f"{pid}: window is the app's construction but has no window_note")
            if "window_min" in graded:
                err(f"{pid}: grades window_min but window_is_dose is not set")
        week = practice.get("per_week")
        if week:
            if week.get("min_sessions", 0) < 1 or week.get("max_sessions", 0) < week.get("min_sessions", 0):
                err(f"{pid}: per_week sessions must satisfy 1 <= min <= max")
            if week.get("total_is_dose") and "per_week_minutes" not in graded:
                err(f"{pid}: per_week.total_is_dose is set but per_week_minutes is ungraded")
            if week.get("max_sessions", 0) > 7:
                err(f"{pid}: per_week cannot ask for more than seven sessions")
            total = week.get("minutes_total")
            if total and not (isinstance(total, list) and len(total) == 2 and total[0] <= total[1]):
                err(f"{pid}: per_week.minutes_total must be [min, max]")
        for field, g in graded.items():
            if field not in {"duration_min", "duration_by_condition", "window_min", "per_week_minutes"}:
                err(f"{pid}: dose_basis names an unknown field {field!r}")
            if g.get("basis") not in basis_allowed:
                err(f"{pid}: dose_basis.{field} basis {g.get('basis')!r} not allowed")
            if not g.get("note"):
                err(f"{pid}: dose_basis.{field} needs a note")
            guard = g.get("verified_guard")
            if guard:
                if g.get("verified") != guard.get("value"):
                    err(f"{pid}: dose_basis.{field} verified is {g.get('verified')!r} but its guard pins {guard.get('value')!r}")
                if not guard.get("reason"):
                    err(f"{pid}: dose_basis.{field} has a guard without a reason")
            if g.get("basis") in {"tested", "within_tested_range"}:
                keys = {s.get("key") for s in p.get("sources", [])}
                ok_key = g.get("source_key") in keys or g.get("source_key") in paper_keys
                if not ok_key:
                    err(f"{pid}: dose_basis.{field} claims {g['basis']} but its source_key resolves to no source or paper")
                if g.get("verified") not in {"abstract_read", "as_described"}:
                    err(f"{pid}: dose_basis.{field} is {g['basis']} but carries no verified value")
                if not g.get("verified_note"):
                    err(f"{pid}: dose_basis.{field} needs a verified_note saying who opened what")
            elif g.get("verified"):
                err(f"{pid}: dose_basis.{field} carries verified but is not tested")
        ev = p.get("evidence", {})
        if ev.get("tier") not in tiers:
            err(f"{pid}: evidence tier {ev.get('tier')!r} not in evidence_scale")
        if not ev.get("summary"):
            err(f"{pid}: evidence.summary is empty")
        if ev.get("tier") == "established" and not ev.get("papers"):
            err(f"{pid}: established tier requires at least one paper; 'well documented' in our own voice is not a source")
        for pap in ev.get("papers", []):
            if "Brown TM" in pap.get("citation", "") and not any("industry" in d.lower() for d in ev.get("disclosures", [])):
                err(f"{pid}: cites the industry-funded Brown 2022 consensus without disclosing its funding")
        if not p.get("sources"):
            err(f"{pid}: no sources")
        for s in p.get("sources", []):
            if s.get("kind") not in KINDS:
                err(f"{pid}: source kind {s.get('kind')!r} not in {sorted(KINDS)}")
            if not s.get("url"):
                err(f"{pid}: source without url: {s.get('title')!r}")
            if s.get("kind") in {"episode", "newsletter"} and not s.get("date"):
                err(f"{pid}: {s['kind']} source without date: {s.get('title')!r}")
            if s.get("kind") == "episode" and not s.get("timestamps"):
                warn(f"{pid}: episode source with no timestamps: {s.get('title')!r}")
        keys = [s.get("key") for s in p.get("sources", [])]
        if any(k is None for k in keys):
            err(f"{pid}: every source needs a key")
        if len(keys) != len(set(keys)):
            err(f"{pid}: duplicate source key within the protocol")
        for var in p.get("variants", []) or []:
            if var.get("source_key") not in keys:
                err(f"{pid}: variant source_key {var.get('source_key')!r} is not one of this protocol's sources")
        vocab = set((lib.get("condition_vocabulary") or {}).get("conditions", []))
        for ci in p.get("contraindications", []) or []:
            if ci.get("condition") not in vocab:
                err(f"{pid}: contraindication condition {ci.get('condition')!r} is not in condition_vocabulary")
            if ci.get("action") not in {"ask_a_clinician", "skip"}:
                err(f"{pid}: contraindication action {ci.get('action')!r} must be ask_a_clinician or skip")
            if not ci.get("note"):
                err(f"{pid}: contraindication for {ci.get('condition')!r} needs a note")
        for c in p.get("conflicts", []) or []:
            if c not in by_id:
                err(f"{pid}: conflict {c!r} is not a protocol id")
        if p.get("optionality") == "reference_only":
            if p["evidence"]["tier"] != "opinion":
                warn(f"{pid}: reference_only but tier is {p['evidence']['tier']!r}")
            if not any("not advice" in t or "not_advice" in t for t in p.get("tags", [])):
                err(f"{pid}: reference_only must carry the not_advice tag")

    # Day template
    day = lib["day"]
    for phase in day["phases"]:
        if phase.get("anchor") not in anchors:
            err(f"phase {phase.get('id')}: anchor not declared")
        for slot in phase["slots"]:
            sid = slot["protocol_id"]
            if sid not in by_id:
                err(f"phase {phase['id']}: unknown protocol {sid!r}")
                continue
            if slot["role"] not in ROLES:
                err(f"phase {phase['id']}: role {slot['role']!r} not in {sorted(ROLES)}")
            if by_id[sid]["optionality"] == "reference_only":
                err(f"phase {phase['id']}: reference_only protocol {sid!r} must not be scheduled")
    for item in day.get("anytime", []):
        if item["protocol_id"] not in by_id:
            err(f"anytime: unknown protocol {item['protocol_id']!r}")
    placed_any = {s["protocol_id"] for ph in day["phases"] for s in ph["slots"]} | {i["protocol_id"] for i in day.get("anytime", [])}
    for pid in placed_any:
        if pid in by_id and by_id[pid]["optionality"] == "reference_only":
            err(f"{pid}: reference_only protocol is placed in the day")
    for pid in day["minimal_day"]["protocols"]:
        if pid not in by_id:
            err(f"minimal_day: unknown protocol {pid!r}")

    # Every scheduled protocol should appear somewhere in the day, or say why not.
    scheduled = {i for i, p in by_id.items() if p["optionality"] != "reference_only"}
    placed = {s["protocol_id"] for ph in day["phases"] for s in ph["slots"]}
    placed |= {i["protocol_id"] for i in day.get("anytime", [])}
    for pid in sorted(scheduled - placed):
        warn(f"{pid}: scheduled protocol is not placed anywhere in the day")

    # Id lock
    if os.path.exists(LOCK):
        lock = load(LOCK)
        locked = set(lock["ids"])
        missing = sorted(locked - set(ids))
        added = sorted(set(ids) - locked)
        for i in missing:
            err(f"id lock: {i} was removed or renamed; that is a migration, not an edit")
        for i in added:
            warn(f"id lock: {i} is new; add it to protocols.id-lock.json deliberately")
    else:
        warn("no protocols.id-lock.json; run with --write-lock to create it")

    # Dose summary must match the data it describes.
    counts_b, verified_b = {}, {}
    for p in lib["protocols"]:
        for field, g in (p["practice"].get("dose_basis") or {}).items():
            counts_b[g["basis"]] = counts_b.get(g["basis"], 0) + 1
            if g.get("verified"):
                verified_b[g["verified"]] = verified_b.get(g["verified"], 0) + 1
    summary = lib.get("dose_summary") or {}
    if summary.get("graded") != sum(counts_b.values()):
        err(f"dose_summary.graded is {summary.get('graded')!r}, expected {sum(counts_b.values())}; run build.py")
    if summary.get("by_basis") != counts_b:
        err("dose_summary.by_basis is stale; run build.py")
    if not summary.get("sentence"):
        err("dose_summary.sentence is missing")
    grouped = {}
    for p in lib["protocols"]:
        for field, g in (p["practice"].get("dose_basis") or {}).items():
            grouped.setdefault(g["basis"], []).append((p["id"], field))
    seen = {}
    for basis, items in (summary.get("groups") or {}).items():
        for item in items:
            seen[(item.get("protocol_id"), item.get("field"))] = basis
    for basis, items in grouped.items():
        for pid, field in items:
            if seen.get((pid, field)) != basis:
                err(f"dose_summary.groups misses or misplaces {pid}.{field}"); break

    # Papers lock must match the papers the entries cite, in both directions.
    lock_path = os.path.join(HERE, "papers.lock.json")
    if os.path.exists(lock_path):
        lock = load(lock_path)
        locked = {x["key"] for x in lock.get("papers", [])}
        cited = {pap.get("key") for p in lib["protocols"] for pap in p.get("evidence", {}).get("papers", []) if pap.get("key")}
        for k in sorted(locked - cited):
            err(f"papers.lock.json lists {k}, which no entry cites")
        for k in sorted(cited - locked):
            err(f"papers.lock.json is missing {k}; run build.py")
    else:
        warn("no papers.lock.json; run build.py")

    # Counts
    counts = lib.get("counts", {})
    expect = {
        "protocols": len(ids),
        "categories": len({p["category"] for p in lib["protocols"]}),
        "scheduled": len(scheduled),
        "reference_only": sum(1 for p in lib["protocols"] if p["optionality"] == "reference_only"),
        "excluded": len(lib["excluded"]),
    }
    for k, v in expect.items():
        if counts.get(k) != v:
            err(f"counts.{k} is {counts.get(k)!r}, expected {v}")

    for w in warnings:
        print("warn:", w)
    for e in errors:
        print("FAIL:", e)
    if errors:
        print(f"\n{len(errors)} error(s), {len(warnings)} warning(s)")
        return 1
    print(f"ok: {len(ids)} protocols, {len(warnings)} warning(s)")
    return 0


if __name__ == "__main__":
    if "--write-lock" in sys.argv:
        lib = load(LIB)
        with open(LOCK, "w", encoding="utf-8") as f:
            json.dump(
                {
                    "note": "Protocol ids are permanent keys. Renaming or removing one is a migration, not an edit.",
                    "ids": [p["id"] for p in lib["protocols"]],
                },
                f,
                indent=2,
            )
            f.write("\n")
        print(f"wrote {LOCK}")
    sys.exit(main())
