#!/usr/bin/env python3
"""Reference implementation of the day assembly described in DAY-DESIGN.md.

This is the executable version of the design: give it a wake time, a bedtime and
today's flags, and it returns the day. The app is free to implement it in Kotlin,
but then the Kotlin and this have to agree, and this is what the tests pin down.

    python3 simulate.py --wake 07:00 --bed 23:00 --date 2026-12-23
    python3 simulate.py --wake 07:00 --bed 23:00 --flags heat,short_night

No network, no dependencies beyond the standard library.
"""
import argparse
import json
import math
import os
from datetime import date as Date

HERE = os.path.dirname(os.path.abspath(__file__))
LIB = os.path.join(HERE, "protocols.json")

CHENNAI = (13.0827, 80.2707)
IST_OFFSET_MIN = 330
MAX_PROMPTS = 3


def parse_hm(value):
    h, m = value.split(":")
    return int(h) * 60 + int(m)


def fmt(minutes):
    minutes %= 1440
    return f"{minutes // 60:02d}:{minutes % 60:02d}"


def sunset_minutes(day, lat=CHENNAI[0], lon=CHENNAI[1]):
    """Sunset as minutes past local midnight, NOAA approximation."""
    n = day.timetuple().tm_yday
    gamma = 2 * math.pi / 365 * (n - 1)
    eqtime = 229.18 * (
        0.000075
        + 0.001868 * math.cos(gamma)
        - 0.032077 * math.sin(gamma)
        - 0.014615 * math.cos(2 * gamma)
        - 0.040849 * math.sin(2 * gamma)
    )
    decl = (
        0.006918
        - 0.399912 * math.cos(gamma)
        + 0.070257 * math.sin(gamma)
        - 0.006758 * math.cos(2 * gamma)
        + 0.000907 * math.sin(2 * gamma)
        - 0.002697 * math.cos(3 * gamma)
        + 0.00148 * math.sin(3 * gamma)
    )
    lat_r = math.radians(lat)
    cos_ha = math.cos(math.radians(90.833)) / (math.cos(lat_r) * math.cos(decl)) - math.tan(lat_r) * math.tan(decl)
    cos_ha = max(-1.0, min(1.0, cos_ha))
    ha = math.degrees(math.acos(cos_ha))
    sunset_utc = 720 - 4 * lon + 4 * ha - eqtime
    return int(round(sunset_utc + IST_OFFSET_MIN)) % 1440


def load(path=LIB):
    with open(path, encoding="utf-8") as f:
        return json.load(f)


# How each scheduled protocol lands on the clock. Everything else falls back to
# the start of its phase window. These are the placements the worked examples in
# DAY-DESIGN.md use.
def placements(wake, bed_abs, sunset, lunch, dinner):
    return {
        "sleep.consistency": (wake, 0),
        "light.morning": (wake + 5, 10),
        "move.morning": (wake + 10, 10),
        "caffeine.delay": (wake + 90, 0),
        "focus.block": (wake + 120, 90),
        "focus.meditation": (wake + 240, 13),
        "caffeine.cutoff": (bed_abs - 600, 0),
        "food.post-meal-walk@lunch": (lunch + 15, 10),
        "food.post-meal-walk@dinner": (dinner + 15, 10),
        "rest.nsdr": (wake + 480, 10),
        "light.afternoon": (min(wake + 540, sunset - 45), 10),
        "light.evening-dim": (bed_abs - 300, 0),
        "food.window": (bed_abs - 180, 0),
        "breath.cyclic-sighing": (bed_abs - 120, 5),
        "sleep.winddown": (bed_abs - 90, 20),
        "sleep.environment": (bed_abs - 30, 0),
    }


PROMPTS = ("light.morning", "focus.block", "light.evening-dim")


# The flags the planner actually branches on, one row each, so the set is
# enumerable from the code instead of implied by an if-chain. `effect` says what
# the flag changes in the plan; a flag whose effect is empty is not a flag.
FLAGS = {
    "sick": "drops training and cold; keeps light, fluids and sleep",
    "heat": "moves light and movement before 08:00, drops the afternoon light, moves the post-meal walk indoors",
    "minimal": "keeps only the minimal-day protocols",
    "short_night": "holds the wake time, moves training later in the week, adds NSDR in the afternoon",
    "travelling": "holds light and meals to local time",
}

# Harness-only switches. They change what the simulator shows, never what the
# app should show, so they get no sentence and are not states.
DEBUG_FLAGS = {"all_optional": "show every optional protocol, for the tests"}

# Keys the planner reads from yesterday's summary.
YESTERDAY_KEYS = {
    "short_sleep": "last night was under the person's own floor",
    "hard_training": "yesterday carried a hard session",
}

# The states, in priority order: the first whose condition holds names the day.
# Every user-facing flag and yesterday key must appear in some state's branches,
# and no state may name a branch that is not one of them; test_contract.py holds
# both directions, so a new planner branch without a sentence fails the build.
STATES = [
    {
        "key": "sick",
        "branches": ("sick",),
        "sentence": "Under the weather. Light, fluids, sleep, and no training.",
        "when": lambda f, y: "sick" in f,
    },
    {
        "key": "short_night_and_hard_training",
        "branches": ("short_night", "short_sleep", "hard_training"),
        "sentence": "Yesterday was a hard session and a short night. Today is light, movement and an early night.",
        "when": lambda f, y: _short(f, y) and y.get("hard_training", False),
    },
    {
        "key": "short_night",
        "branches": ("short_night", "short_sleep"),
        "sentence": "Short night. Light early, coffee later, and an early night.",
        "when": lambda f, y: _short(f, y),
    },
    {
        "key": "hard_training",
        "branches": ("hard_training",),
        "sentence": "Hard session yesterday. Today keeps the light and takes the load off.",
        "when": lambda f, y: y.get("hard_training", False),
    },
    {
        "key": "travelling",
        "branches": ("travelling",),
        "sentence": "New time zone. Light and meals on local time.",
        "when": lambda f, y: "travelling" in f,
    },
    {
        "key": "heat",
        "branches": ("heat",),
        "sentence": "Hot day. Outside early, indoors at midday.",
        "when": lambda f, y: "heat" in f,
    },
    {
        "key": "minimal",
        "branches": ("minimal",),
        "sentence": "A collapsed day. Three things still happen: light, the caffeine cut-off, lights down.",
        "when": lambda f, y: "minimal" in f,
    },
    {
        "key": "default",
        "branches": (),
        "sentence": "A normal day. Light, movement, and one block of real work.",
        "when": lambda f, y: True,
    },
]


def _short(flags, yesterday):
    return "short_night" in flags or yesterday.get("short_sleep", False)


def state_for(flags=(), yesterday=None):
    """The state that names today, as a key. The last state is the default."""
    flags, yesterday = set(flags), yesterday or {}
    for state in STATES:
        if state["when"](flags, yesterday):
            return state["key"]
    return STATES[-1]["key"]


def headline(flags=(), yesterday=None):
    """The one sentence at the top of the screen, from today's flags and yesterday.

    Generated rather than authored, for the same reason the dose summary is: a
    hand-written line drifts from the day it describes. Read off STATES rather
    than an if-chain, so the set of possible sentences is enumerable and the
    contract test can compare it with the planner's branches.
    """
    flags, yesterday = set(flags), yesterday or {}
    key = state_for(flags, yesterday)
    return next(s["sentence"] for s in STATES if s["key"] == key)


def build_day(lib, wake="07:00", bed="23:00", day=None, flags=(), lunch="13:00", dinner="20:00",
              lat=CHENNAI[0], lon=CHENNAI[1], conditions=(), yesterday=None):
    day = day or Date.today()
    flags = set(flags)
    yesterday = dict(yesterday or {})
    unknown_y = set(yesterday) - set(YESTERDAY_KEYS)
    if unknown_y:
        raise ValueError(f"unknown yesterday key(s) {sorted(unknown_y)}; add them to YESTERDAY_KEYS with what the planner does about them")
    unknown = flags - set(FLAGS) - set(DEBUG_FLAGS)
    if unknown:
        raise ValueError(f"unknown flag(s) {sorted(unknown)}; add them to FLAGS with the change they make, or to DEBUG_FLAGS if they are harness-only")
    conditions = set(conditions)
    by_id = {p["id"]: p for p in lib["protocols"]}
    wake_min = parse_hm(wake)
    bed_min = parse_hm(bed)
    bed_abs = bed_min + 1440 if bed_min <= wake_min else bed_min
    sunset = sunset_minutes(day, lat, lon)
    table = placements(wake_min, bed_abs, sunset, parse_hm(lunch), parse_hm(dinner))

    slots, dropped, notes = [], [], []

    for phase in lib["day"]["phases"]:
        base = wake_min if phase["anchor"] == "wake" else bed_abs
        phase_start, phase_end = base + phase["from_min"], base + phase["to_min"]
        for slot in sorted(phase["slots"], key=lambda s: s.get("order", 0)):
            pid = slot["protocol_id"]
            protocol = by_id[pid]
            if protocol["optionality"] == "reference_only":
                continue
            if yesterday.get("hard_training") and pid == "cold.exposure":
                dropped.append((pid, "hard session yesterday"))
                continue
            if "sick" in flags and pid in {"train.timing", "cold.exposure"}:
                dropped.append((pid, "sick"))
                continue
            blocked = [c for c in protocol.get("contraindications", []) if c["condition"] in conditions]
            if any(c["action"] == "skip" for c in blocked):
                dropped.append((pid, "condition:" + ",".join(c["condition"] for c in blocked if c["action"] == "skip")))
                continue
            if any(c["action"] == "ask_a_clinician" for c in blocked):
                notes.append(f"{pid}: ask a clinician first ({', '.join(c['condition'] for c in blocked if c['action'] == 'ask_a_clinician')})")
            if "heat" in flags and pid == "light.afternoon":
                dropped.append((pid, "heat"))
                continue
            if "minimal" in flags and pid not in lib["day"]["minimal_day"]["protocols"]:
                dropped.append((pid, "minimal day"))
                continue
            if slot["role"] == "optional" and "all_optional" not in flags:
                continue
            key = pid
            if pid == "food.post-meal-walk":
                key = "food.post-meal-walk@lunch" if phase["id"] == "phase.midday" else "food.post-meal-walk@dinner"
            start, duration = table.get(key, (phase_start, 0))
            if "heat" in flags and pid in {"light.morning", "move.morning"}:
                start = min(start, wake_min + 60)
                notes.append(f"{pid}: shade, water, before 08:00")
            if "heat" in flags and pid == "food.post-meal-walk":
                notes.append(f"{pid}: indoors or standing, not in the sun")
            end = start + duration
            if start < phase_start:
                start = phase_start
                end = start + duration
            if start > phase_end:
                dropped.append((pid, "outside its window"))
                continue
            slots.append({
                "protocol_id": pid, "role": slot["role"], "phase": phase["id"],
                "start": start, "end": end, "start_hm": fmt(start), "end_hm": fmt(end),
                "prompt": False,
            })

    slots.sort(key=lambda s: (s["start"], s["end"]))

    # Collisions: an earlier slot wins, the later one moves to its end, and is
    # dropped if that pushes it past its phase.
    resolved = []
    for slot in slots:
        if resolved and slot["start"] < resolved[-1]["end"] and slot["end"] > slot["start"]:
            shift = resolved[-1]["end"] - slot["start"]
            slot["start"] += shift
            slot["end"] += shift
            slot["start_hm"], slot["end_hm"] = fmt(slot["start"]), fmt(slot["end"])
            if slot["start"] > slot["end"] + 1440:
                dropped.append((slot["protocol_id"], "collision"))
                continue
        resolved.append(slot)

    # Prompts: the morning anchor, the first block, the evening dim. Never more
    # than three, and never after lights down.
    used = 0
    for slot in resolved:
        if used >= MAX_PROMPTS:
            break
        if slot["protocol_id"] in PROMPTS and slot["role"] != "optional":
            slot["prompt"] = True
            used += 1

    if yesterday.get("hard_training"):
        notes.append("hard session yesterday: no second session today, keep the walk easy, no cold within four hours")
    if yesterday.get("short_sleep") and "short_night" not in flags:
        notes.append("short sleep last night: same day as a short night, wake time held and NSDR in the afternoon")
    if "sick" in flags:
        notes.append("sick: no training, no cold, fluids and an early night; the light and the cut-off still count")
    if "short_night" in flags:
        notes.append("short night: wake time held, training moves later in the week, NSDR in the afternoon")
    if "travelling" in flags:
        notes.append("travelling: anchors are local time, the day is not counted as missed")
    if "minimal" in flags:
        notes.append("minimal day: only the anchors and the evening dim are shown")

    return {
        "headline": headline(flags, yesterday),
        "state": state_for(flags, yesterday),
        "yesterday": sorted(yesterday),
        "date": day.isoformat(),
        "wake": fmt(wake_min),
        "bed": fmt(bed_abs),
        "sunset": fmt(sunset),
        "flags": sorted(flags),
        "slots": resolved,
        "prompts": sum(1 for s in resolved if s["prompt"]),
        "dropped": dropped,
        "notes": notes,
    }


def main():
    ap = argparse.ArgumentParser(description="Assemble a day from the protocol library.")
    ap.add_argument("--wake", default="07:00")
    ap.add_argument("--bed", default="23:00")
    ap.add_argument("--date", default=None)
    ap.add_argument("--flags", default="", help="comma separated: heat, sick, short_night, travelling, minimal")
    ap.add_argument("--yesterday", default="", help="comma separated: hard_training, short_sleep")
    ap.add_argument("--lunch", default="13:00")
    ap.add_argument("--dinner", default="20:00")
    ap.add_argument("--json", action="store_true")
    args = ap.parse_args()
    day = Date.fromisoformat(args.date) if args.date else Date.today()
    yday = {k: True for k in args.yesterday.split(",") if k}
    out = build_day(load(), args.wake, args.bed, day, [f for f in args.flags.split(",") if f],
                    lunch=args.lunch, dinner=args.dinner, yesterday=yday)
    if args.json:
        print(json.dumps(out, indent=2))
        return
    print(f"{out['date']}  wake {out['wake']}  bed {out['bed']}  sunset {out['sunset']}  flags {out['flags'] or 'none'}")
    for s in out["slots"]:
        mark = "*" if s["prompt"] else " "
        print(f" {mark} {s['start_hm']}-{s['end_hm']}  {s['protocol_id']} ({s['role']})")
    for pid, why in out["dropped"]:
        print(f"   dropped {pid}: {why}")
    for note in out["notes"]:
        print(f"   note: {note}")
    print(f" prompts: {out['prompts']}")


if __name__ == "__main__":
    main()
