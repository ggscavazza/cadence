#!/usr/bin/env python3
"""Build core/src/main/resources/catalog.json from MoveKit's published index.

The app ships the slice of the MoveKit library that needs nothing but a floor, a
wall, or one piece of portable kit: no benches, barbells, machines or cables.

    python3 tools/build_catalog.py exercises.json > core/src/main/resources/catalog.json

Source: https://github.com/movekit-dev/exercise-database (data/exercises.json)
Licence: CC BY 4.0, attribution "Exercise data by MoveKit, movekit.com".
"""

import json
import sys

PORTABLE_KIT = {
    "Bodyweight",
    "Dumbbell",
    "Kettlebell",
    "Band",
    "Pull-up Bar",
    "Suspension Straps",
    "Weight Plate",
    "Chair",
    "Wall",
    "Box",
    "Towel",
}

FIELDS = [
    "slug",
    "name",
    "primaryMuscles",
    "secondaryMuscles",
    "equipment",
    "movementPattern",
    "difficulty",
    "met",
    "mechanic",
    "forceType",
    "isUnilateral",
]


def main() -> int:
    if len(sys.argv) != 2:
        print(__doc__.strip(), file=sys.stderr)
        return 2

    with open(sys.argv[1], encoding="utf-8") as handle:
        source = json.load(handle)

    records = source["exercises"] if isinstance(source, dict) else source
    kept = [
        {field: record[field] for field in FIELDS}
        for record in records
        if all(item in PORTABLE_KIT for item in record["equipment"])
    ]
    kept.sort(key=lambda record: record["slug"])

    json.dump(kept, sys.stdout, ensure_ascii=False, separators=(",", ":"))
    sys.stdout.write("\n")
    print(f"{len(kept)} of {len(records)} exercises kept", file=sys.stderr)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
