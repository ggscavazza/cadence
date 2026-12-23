#!/usr/bin/env python3
"""Tests for simulate.py: the day assembly rules in DAY-DESIGN.md.

    python3 test_day.py

Each test names the rule it pins down. If the Kotlin implementation disagrees
with this file, one of them is wrong and the rule is the tie-breaker.
"""
import unittest
from datetime import date

import simulate


class DayAssembly(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.lib = simulate.load()
        cls.dec = date(2026, 12, 23)
        cls.jun = date(2026, 6, 21)

    def day(self, **kw):
        kw.setdefault("day", self.dec)
        return simulate.build_day(self.lib, **kw)

    def ids(self, out):
        return [s["protocol_id"] for s in out["slots"]]

    def test_office_day_shape(self):
        out = self.day(wake="07:00", bed="23:00")
        ids = self.ids(out)
        for expected in ["sleep.consistency", "light.morning", "caffeine.delay",
                         "focus.block", "caffeine.cutoff", "rest.nsdr",
                         "light.afternoon", "light.evening-dim", "food.window",
                         "sleep.winddown", "sleep.environment"]:
            self.assertIn(expected, ids)
        self.assertEqual(out["slots"][0]["start_hm"], "07:00")
        self.assertEqual(out["slots"][-1]["start_hm"], "22:30")  # room set up half an hour before bed
        bed = simulate.parse_hm(out["bed"])
        for slot in out["slots"]:
            self.assertLessEqual(slot["start"], bed)

    def test_offsets_follow_wake_and_bed(self):
        out = self.day(wake="08:30", bed="00:30")
        by = {s["protocol_id"]: s for s in out["slots"]}
        self.assertEqual(by["light.morning"]["start_hm"], "08:35")
        self.assertEqual(by["caffeine.delay"]["start_hm"], "10:00")
        self.assertEqual(by["caffeine.cutoff"]["start_hm"], "14:30")
        self.assertEqual(by["sleep.winddown"]["start_hm"], "23:00")

    def test_prompt_cap(self):
        for flags in [(), ("heat",), ("short_night",), ("travelling",)]:
            out = self.day(flags=flags)
            self.assertLessEqual(out["prompts"], 3, flags)

    def test_no_reference_only_protocol_is_ever_scheduled(self):
        reference = {p["id"] for p in self.lib["protocols"] if p["optionality"] == "reference_only"}
        for flags in [(), ("heat",), ("sick",), ("minimal",), ("short_night",)]:
            out = self.day(flags=flags)
            self.assertFalse(reference & set(self.ids(out)), flags)

    def test_afternoon_light_is_clamped_before_sunset(self):
        out = self.day()
        sunset = simulate.parse_hm(out["sunset"])
        light = {s["protocol_id"]: s for s in out["slots"]}["light.afternoon"]
        self.assertLessEqual(light["start"], sunset - 45)

    def test_sunset_changes_with_season(self):
        dec = self.day(day=self.dec)
        jun = self.day(day=self.jun)
        self.assertLess(simulate.parse_hm(dec["sunset"]), simulate.parse_hm(jun["sunset"]))
        self.assertLessEqual(simulate.parse_hm(dec["sunset"]), simulate.parse_hm("18:00"))

    def test_heat_drops_afternoon_light_and_moves_the_walk_indoors(self):
        out = self.day(flags=("heat",))
        self.assertNotIn("light.afternoon", self.ids(out))
        self.assertIn(("light.afternoon", "heat"), out["dropped"])
        self.assertTrue(any("indoors or standing" in n for n in out["notes"]))
        for slot in out["slots"]:
            if slot["protocol_id"] in {"light.morning", "move.morning"}:
                self.assertLessEqual(slot["start"], simulate.parse_hm("08:00"))

    def test_sick_day_drops_training_and_cold(self):
        out = self.day(flags=("sick",))
        self.assertNotIn("train.timing", self.ids(out))
        self.assertNotIn("cold.exposure", self.ids(out))

    def test_minimal_day_keeps_three(self):
        out = self.day(flags=("minimal",))
        ids = set(self.ids(out))
        for pid in self.lib["day"]["minimal_day"]["protocols"]:
            self.assertIn(pid, ids)
        self.assertNotIn("rest.nsdr", ids)

    def test_slots_never_overlap(self):
        for flags in [(), ("heat",), ("short_night",)]:
            slots = self.day(flags=flags)["slots"]
            for a, b in zip(slots, slots[1:]):
                self.assertLessEqual(a["end"], b["start"], (flags, a, b))

    def test_travel_day_says_anchors_are_local(self):
        out = self.day(flags=("travelling",))
        self.assertTrue(any("local time" in n for n in out["notes"]))


    def test_a_skipped_condition_drops_the_protocol(self):
        out = self.day(conditions=("panic_disorder",))
        self.assertNotIn("caffeine.cutoff", self.ids(out))
        self.assertIn(("caffeine.cutoff", "condition:panic_disorder"), out["dropped"])

    def test_a_clinician_condition_keeps_the_protocol_with_a_note(self):
        out = self.day(conditions=("cardiovascular_disease",))
        self.assertIn("move.morning", self.ids(out))
        self.assertTrue(any("ask a clinician" in n and "cardiovascular_disease" in n for n in out["notes"]))

    def test_no_conditions_means_no_extra_notes(self):
        out = self.day()
        self.assertFalse(any("ask a clinician" in n for n in out["notes"]))


    def test_headline_is_generated_from_state(self):
        self.assertIn("hard session", simulate.headline((), {"hard_training": True}).lower())
        self.assertIn("short night", simulate.headline(("short_night",)).lower())
        self.assertIn("new time zone", simulate.headline(("travelling",)).lower())
        self.assertIn("hot day", simulate.headline(("heat",)).lower())
        self.assertIn("normal day", simulate.headline().lower())

    def test_headline_is_one_sentence_and_has_no_percentage(self):
        for flags in [(), ("short_night",), ("heat",), ("travelling",), ("sick",)]:
            line = simulate.headline(flags)
            self.assertLessEqual(len(line), 120, line)
            self.assertNotIn("%", line)
            self.assertGreaterEqual(line.count("."), 1)

    def test_every_scheduled_slot_maps_to_a_real_protocol(self):
        by_id = {p["id"] for p in self.lib["protocols"]}
        for slot in self.day()["slots"]:
            self.assertIn(slot["protocol_id"], by_id)


if __name__ == "__main__":
    unittest.main(verbosity=2)
