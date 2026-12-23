#!/usr/bin/env python3
"""Generate the week fixtures, the same way fixtures.py generates the day ones.

    python3 week_fixtures.py            # write week_fixtures/*.json
    python3 week_fixtures.py --check    # fail if the files are stale

The week is where the volume rules meet the swap rule, so the case that matters
most is a week with a missed session: the session moves, the minutes do not
double, and the week total stays honest even when it has to go short.
"""
import json
import os
import sys
from datetime import date

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import week  # noqa: E402

START = date(2026, 12, 21)
OUT = os.path.join(HERE, "week_fixtures")

CASES = [
    ("ordinary_week", {}, "A plain week with nothing training-shaped in it."),
    ("training_week", {"training_days": (1, 3)}, "Two training days, so cold has to stay off them."),
    ("swapped_block", {"training_days": (1, 3), "missed": "first_cold"}, "A missed cold session that moves instead of doubling."),
    ("no_free_day", {"training_days": (0, 1, 2, 3, 4, 5), "missed": "last_cold"}, "Nowhere to move the session, so the week goes short."),
    ("contraindicated_week", {"conditions": ("cardiovascular_disease",)}, "A condition that routes cold to a clinician."),
    ("mornings_partial", {"morning_offsets": (0, 1, 2, 3, 4, 6, 7, 9, 11)}, "Nine of fourteen mornings: the count is a phrase, never a percentage."),
]


def build(name, kwargs, why):
    kwargs = dict(kwargs)
    if "morning_offsets" in kwargs:
        from datetime import timedelta
        end = START + timedelta(days=6)
        kwargs["mornings_done"] = tuple(end - timedelta(days=o) for o in kwargs.pop("morning_offsets"))
    base = week.week_plan(week.load(), START, training_days=kwargs.get("training_days", ()),
                          conditions=kwargs.get("conditions", ()))
    missed = kwargs.pop("missed", None)
    if missed == "first_cold" and base["weekly"]["cold"]["days"]:
        kwargs["missed"] = base["weekly"]["cold"]["days"][0]
    elif missed == "last_cold" and base["weekly"]["cold"]["days"]:
        kwargs["missed"] = base["weekly"]["cold"]["days"][-1]
    plan = week.week_plan(week.load(), START, **{k: v for k, v in kwargs.items()})
    return {
        "name": name,
        "why": why,
        "input": {"start": START.isoformat(), "wake": "07:00", "bed": "23:00",
                  "training_days": list(kwargs.get("training_days", ())),
                  "conditions": list(kwargs.get("conditions", ())),
                  "missed": plan["weekly"]["missed"]},
        "weekly": plan["weekly"],
        "morning_line": plan["morning_line"],
        "notes": plan["notes"],
        "days": [
            {
                "date": d["date"],
                "weekday": d["weekday"],
                "state": d["state"],
                "headline": d["headline"],
                "slots": len(d["slots"]),
                "prompts": sum(1 for s in d["slots"] if s.get("prompt")),
                "dropped": [{"protocol_id": pid, "reason": reason} for pid, reason in d["dropped"]],
                "weekly": d["weekly"],
            }
            for d in plan["days"]
        ],
    }


def main(argv):
    check = "--check" in argv
    made = {name: build(name, kwargs, why) for name, kwargs, why in CASES}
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
    if check:
        if stale:
            print("stale week fixtures: " + ", ".join(stale))
            print("run: python3 week_fixtures.py")
            return 1
        print(f"ok: {len(made)} week fixtures are current")
        return 0
    print(f"wrote {len(made)} week fixtures to week_fixtures/")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
