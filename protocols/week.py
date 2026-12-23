#!/usr/bin/env python3
"""The week view: the protocols whose unit is the week, on top of the day plan.

    python3 week.py --start 2026-12-21 --wake 07:00 --bed 23:00

Three things are week-shaped and the day template cannot express them:

- cold exposure, 11 minutes across two to four sessions;
- box breathing, once or twice a week;
- the morning-light count over fourteen days, which is the only number the app
  keeps, and which is never rendered as a percentage.

No network, standard library only.
"""
import argparse
import json
import os
from datetime import date as Date, timedelta

import simulate

HERE = os.path.dirname(os.path.abspath(__file__))
LIB = os.path.join(HERE, "protocols.json")


def load(path=LIB):
    with open(path, encoding="utf-8") as f:
        return json.load(f)


def split_minutes(total, sessions):
    """Spread a weekly minute total across sessions, whole minutes, largest first."""
    base, extra = divmod(total, sessions)
    return [base + 1] * extra + [base] * (sessions - extra)


def spread_days(sessions, avoid=(), length=7):
    """Evenly spaced days in a week, never consecutive, avoiding days when possible."""
    if sessions <= 0:
        return []
    step = length / sessions
    picks = [int(round(i * step)) % length for i in range(sessions)]
    picks = sorted(set(picks))
    while len(picks) < sessions:
        for d in range(length):
            if d not in picks:
                picks.append(d)
                break
        picks = sorted(set(picks))
    for i in range(1, len(picks)):
        if picks[i] == picks[i - 1] + 1:
            for d in range(length):
                if d not in picks and d not in avoid:
                    picks[i] = d
                    picks.sort()
                    break
    if avoid:
        kept = [d for d in picks if d not in avoid]
        spare = [d for d in range(length) if d not in kept and d not in avoid]
        while len(kept) < sessions and spare:
            kept.append(spare.pop(0))
        picks = sorted(kept)
    return picks[:sessions]


def gate_note(protocol, conditions):
    """The clinician line a weekly protocol must carry, or an empty string."""
    gates = [c for c in protocol.get("contraindications", []) if c["condition"] in set(conditions)]
    ask = [c for c in gates if c["action"] == "ask_a_clinician"]
    if not ask:
        return ""
    return "Ask a clinician first (" + ", ".join(c["condition"] for c in ask) + ")"


def morning_line(done_dates, today, window=14):
    """The only number the app keeps, in words."""
    start = today - timedelta(days=window - 1)
    count = sum(1 for d in done_dates if start <= d <= today)
    return f"{count} of {window} mornings"


def week_plan(lib, start, wake="07:00", bed="23:00", flags_by_date=None, training_days=(), mornings_done=(), conditions=()):
    flags_by_date = flags_by_date or {}
    by_id = {p["id"]: p for p in lib["protocols"]}
    cold = by_id["cold.exposure"]["practice"]["per_week"]
    box = by_id["breath.box"]["practice"]["per_week"]

    cold_sessions = min(cold["max_sessions"], max(cold["min_sessions"], 3))
    cold_minutes = split_minutes(cold["minutes_total"][1], cold_sessions)
    training = {int(d) for d in training_days}
    cold_days = spread_days(cold_sessions, avoid=training)
    box_sessions = min(box["max_sessions"], max(box["min_sessions"], 2))
    box_days = spread_days(box_sessions, avoid=set(cold_days) | training)

    days = []
    for i in range(7):
        d = start + timedelta(days=i)
        plan = simulate.build_day(lib, wake, bed, d, flags_by_date.get(i, ()), conditions=conditions)
        plan["weekday"] = d.strftime("%a")
        plan["weekly"] = []
        if i in cold_days:
            plan["weekly"].append({"protocol_id": "cold.exposure", "minutes": cold_minutes[cold_days.index(i)],
                                   "note": gate_note(by_id["cold.exposure"], conditions)})
        if i in box_days:
            plan["weekly"].append({"protocol_id": "breath.box", "minutes": 3,
                                   "note": gate_note(by_id["breath.box"], conditions)})
        days.append(plan)

    total_cold = sum(s["minutes"] for d in days for s in d["weekly"] if s["protocol_id"] == "cold.exposure")
    notes = []
    if training & set(cold_days):
        notes.append("cold lands on a training day: do it before the session, never within four hours after")
    return {
        "start": start.isoformat(),
        "days": days,
        "weekly": {
            "cold": {"sessions": len(cold_days), "minutes": total_cold, "days": sorted(cold_days)},
            "box": {"sessions": len(box_days), "days": sorted(box_days)},
        },
        "morning_line": morning_line(mornings_done, start + timedelta(days=6)),
        "notes": notes,
    }


def main():
    ap = argparse.ArgumentParser(description="Plan a week from the protocol library.")
    ap.add_argument("--start", default=None, help="Monday of the week, yyyy-mm-dd")
    ap.add_argument("--wake", default="07:00")
    ap.add_argument("--bed", default="23:00")
    ap.add_argument("--training-days", default="", help="comma separated day indexes 0-6")
    ap.add_argument("--json", action="store_true")
    args = ap.parse_args()
    start = Date.fromisoformat(args.start) if args.start else Date.today()
    training = [int(x) for x in args.training_days.split(",") if x.strip()]
    out = week_plan(load(), start, args.wake, args.bed, training_days=training)
    if args.json:
        print(json.dumps(out, indent=2))
        return
    print(f"week of {out['start']}   morning line: {out['morning_line']}")
    for i, d in enumerate(out["days"]):
        extra = ", ".join(f"{s['protocol_id']} {s['minutes']}m" for s in d["weekly"]) or ""
        print(f" {d['weekday']} {d['date']}  {len(d['slots'])} slots, {d['prompts']} prompts  {extra}")
    w = out["weekly"]
    print(f" cold: {w['cold']['sessions']} sessions, {w['cold']['minutes']} minutes total")
    print(f" box:  {w['box']['sessions']} sessions")
    for n in out["notes"]:
        print(f" note: {n}")


if __name__ == "__main__":
    main()
