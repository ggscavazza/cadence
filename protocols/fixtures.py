#!/usr/bin/env python3
"""Generate the day fixtures the screen loop builds against.

    python3 fixtures.py            # write fixtures/*.json
    python3 fixtures.py --check    # fail if the files are stale

A hand-written sample drifts from the generator and the drift is invisible: the
sample keeps rendering correctly while the app it was written for has moved on.
So the fixtures are generated from simulate.py, by a script that lives beside it,
and check.py refuses a stale set.

Every fixture carries the things the screen has to draw and would be easy to
forget: the state key, the headline sentence, the notes, the drops with their
reasons, and any clinician line. The date is fixed so the files are stable.
"""
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import simulate  # noqa: E402

DAY = simulate.Date(2026, 12, 23)
OUT = os.path.join(HERE, "fixtures")

CASES = [
    ("ordinary", [], {}, (), "Nothing unusual. The baseline day."),
    ("short_night", ["short_night"], {}, (), "Six hours or less. Wake time held, training moves later in the week."),
    ("hard_session_yesterday", [], {"hard_training": True}, (), "A hard session yesterday, so the load comes off today."),
    ("heat", ["heat"], {}, (), "Chennai in the hot months: outside early, indoors at midday."),
    ("travelling", ["travelling"], {}, (), "New time zone. Anchors go to local time and the day is not counted as missed."),
    ("sick", ["sick"], {}, (), "Unwell: no training, no cold, light and the cut-off still count."),
    ("collapsed", ["minimal"], {}, (), "A collapsed day. Three things still happen."),
    ("short_night_and_hard_session", ["short_night"], {"hard_training": True}, (),
     "Both at once: the worst combination the day model knows about, and the only state with no other fixture."),
    ("clinician", ["all_optional"], {}, ("cardiovascular_disease",),
     "A condition that routes to a clinician, shown on a day that schedules the protocol it gates."),
]


def build(name, flags, yesterday, conditions, why):
    plan = simulate.build_day(
        simulate.load(), wake="07:00", bed="23:00", day=DAY,
        flags=flags, conditions=conditions, yesterday=yesterday,
    )
    clinician = [n for n in plan["notes"] if "clinician" in n]
    return {
        "name": name,
        "why": why,
        "input": {
            "date": DAY.isoformat(),
            "wake": "07:00",
            "bed": "23:00",
            "flags": list(flags),
            "yesterday": dict(yesterday),
            "conditions": list(conditions),
        },
        "state": plan["state"],
        "headline": plan["headline"],
        "slots": [
            {
                "protocol_id": s["protocol_id"],
                "start": s["start"],
                "end": s["end"],
                "clock": s.get("clock"),
                "phase": s.get("phase"),
                "role": s.get("role"),
                "prompt": bool(s.get("prompt")),
            }
            for s in plan["slots"]
        ],
        "notes": plan["notes"],
        "dropped": [{"protocol_id": pid, "reason": reason} for pid, reason in plan["dropped"]],
        "clinician": clinician,
        "counts": {
            "slots": len(plan["slots"]),
            "prompts": sum(1 for s in plan["slots"] if s.get("prompt")),
            "notes": len(plan["notes"]),
            "dropped": len(plan["dropped"]),
        },
    }


def generate():
    return {name: build(name, flags, yesterday, conditions, why)
            for name, flags, yesterday, conditions, why in CASES}


def main(argv):
    check = "--check" in argv
    made = generate()
    stale = []
    if not check:
        os.makedirs(OUT, exist_ok=True)
    for name, fixture in made.items():
        path = os.path.join(OUT, name + ".json")
        text = json.dumps(fixture, indent=2, ensure_ascii=False) + "\n"
        if check:
            if not os.path.exists(path):
                stale.append(name + " (missing)")
                continue
            with open(path, encoding="utf-8") as f:
                if f.read() != text:
                    stale.append(name)
        else:
            with open(path, "w", encoding="utf-8") as f:
                f.write(text)
    index = os.path.join(OUT, "index.json")
    index_text = json.dumps(
        {"generated_from": "simulate.py", "date": DAY.isoformat(),
         "cases": [{"name": n, "state": made[n]["state"], "why": made[n]["why"]} for n in made]},
        indent=2, ensure_ascii=False) + "\n"
    if check:
        with open(index, encoding="utf-8") as f:
            if f.read() != index_text:
                stale.append("index.json")
        if stale:
            print("stale fixtures: " + ", ".join(stale))
            print("run: python3 fixtures.py")
            return 1
        print(f"ok: {len(made)} fixtures are current")
        return 0
    with open(index, "w", encoding="utf-8") as f:
        f.write(index_text)
    print(f"wrote {len(made)} fixtures to fixtures/")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
