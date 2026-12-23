#!/usr/bin/env python3
"""Tests for week.py: the week-shaped protocols and the morning count.

    python3 test_week.py
"""
import re
import unittest
from datetime import date, timedelta

import simulate
import week


class WeekPlan(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.lib = simulate.load()
        cls.start = date(2026, 12, 21)  # a Monday

    def plan(self, **kw):
        return week.week_plan(self.lib, self.start, **kw)

    def test_cold_is_two_to_four_sessions_totalling_eleven_minutes(self):
        out = self.plan()
        cold = out["weekly"]["cold"]
        self.assertGreaterEqual(cold["sessions"], 2)
        self.assertLessEqual(cold["sessions"], 4)
        self.assertEqual(cold["minutes"], 11)

    def test_cold_sessions_are_not_consecutive(self):
        days = self.plan()["weekly"]["cold"]["days"]
        for a, b in zip(days, days[1:]):
            self.assertGreater(b - a, 1, days)

    def test_box_breathing_is_once_or_twice(self):
        self.assertIn(self.plan()["weekly"]["box"]["sessions"], (1, 2))

    def test_morning_line_is_a_count_in_words(self):
        line = self.plan()["morning_line"]
        self.assertRegex(line, r"^\d+ of 14 mornings$")
        self.assertNotIn("%", line)

    def test_morning_count_respects_the_fourteen_day_window(self):
        today = self.start + timedelta(days=6)
        done = [today - timedelta(days=n) for n in range(0, 14)]  # 14 mornings
        done += [today - timedelta(days=20)]  # outside the window
        out = week.week_plan(self.lib, self.start, mornings_done=done)
        self.assertEqual(out["morning_line"], "14 of 14 mornings")
        done_short = [today - timedelta(days=n) for n in range(0, 3)]
        out = week.week_plan(self.lib, self.start, mornings_done=done_short)
        self.assertEqual(out["morning_line"], "3 of 14 mornings")

    def test_cold_avoids_training_days_when_it_can(self):
        out = self.plan(training_days=[0, 2, 4])
        cold_days = set(out["weekly"]["cold"]["days"])
        self.assertFalse(cold_days & {0, 2, 4}, cold_days)

    def test_every_day_has_a_plan_and_a_prompt_cap(self):
        out = self.plan()
        self.assertEqual(len(out["days"]), 7)
        for d in out["days"]:
            self.assertTrue(d["slots"])
            self.assertLessEqual(d["prompts"], 3)


    def test_weekly_cold_carries_the_clinician_note(self):
        out = self.plan(conditions=("cardiovascular_disease",))
        self.assertGreaterEqual(out["weekly"]["cold"]["sessions"], 2)
        notes = [s.get("note", "") for d in out["days"] for s in d["weekly"] if s["protocol_id"] == "cold.exposure"]
        self.assertTrue(any("Ask a clinician first" in n and "cardiovascular_disease" in n for n in notes), notes)

    def test_no_conditions_means_no_weekly_gate_notes(self):
        out = self.plan()
        notes = [s.get("note", "") for d in out["days"] for s in d["weekly"]]
        self.assertFalse(any(notes), notes)

    def test_weekly_protocols_are_not_in_the_daily_template(self):
        for d in self.plan()["days"]:
            ids = {s["protocol_id"] for s in d["slots"]}
            self.assertNotIn("cold.exposure", ids)
            self.assertNotIn("breath.box", ids)


    def test_a_missed_cold_session_moves_and_never_doubles(self):
        lib = week.load()
        start = date(2026, 12, 21)
        base = week.week_plan(lib, start)
        self.assertTrue(base["weekly"]["cold"]["days"], "this test would pass with no cold sessions to miss")
        missed_day = base["weekly"]["cold"]["days"][0]
        after = week.week_plan(lib, start, missed=missed_day)
        self.assertEqual(after["weekly"]["cold"]["minutes"], base["weekly"]["cold"]["minutes"],
                         "the week total must not grow when a session is missed")
        self.assertEqual(after["weekly"]["cold"]["sessions"], base["weekly"]["cold"]["sessions"])
        self.assertNotIn(missed_day, after["weekly"]["cold"]["days"])
        self.assertTrue(any("moved to day" in n for n in after["notes"]), after["notes"])

    def test_a_missed_cold_session_avoids_training_days_and_back_to_back_days(self):
        lib = week.load()
        start = date(2026, 12, 21)
        base = week.week_plan(lib, start, training_days=(1, 3))
        missed_day = base["weekly"]["cold"]["days"][0]
        after = week.week_plan(lib, start, training_days=(1, 3), missed=missed_day)
        for d in after["weekly"]["cold"]["days"]:
            self.assertNotIn(d, (1, 3), "cold must not land on a training day")
        days = sorted(after["weekly"]["cold"]["days"])
        adjacent = [b - a for a, b in zip(days, days[1:]) if b - a < 2]
        if adjacent:
            self.assertTrue(any("next to another cold session" in n for n in after["notes"]),
                            f"cold days {days} sit next to each other with no note saying so")

    def test_a_missed_session_with_no_free_day_goes_short_not_doubled(self):
        lib = week.load()
        start = date(2026, 12, 21)
        base = week.week_plan(lib, start, training_days=(0, 1, 2, 3, 4, 5))
        self.assertTrue(base["weekly"]["cold"]["days"], "the base week needs a cold session to miss")
        missed_day = base["weekly"]["cold"]["days"][-1]
        after = week.week_plan(lib, start, training_days=(0, 1, 2, 3, 4, 5), missed=missed_day)
        self.assertLess(after["weekly"]["cold"]["minutes"], base["weekly"]["cold"]["minutes"])
        self.assertTrue(any("week is short" in n for n in after["notes"]), after["notes"])

    def test_week_fixtures_are_current(self):
        import subprocess
        import sys as _sys
        r = subprocess.run([_sys.executable, "week_fixtures.py", "--check"], capture_output=True, text=True)
        self.assertEqual(r.returncode, 0, r.stdout + r.stderr)

if __name__ == "__main__":
    unittest.main(verbosity=2)
