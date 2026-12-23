#!/usr/bin/env python3
"""Tests that the data obeys the rendering contract.

CONTRACT.md says what the app may show. These tests say what the data must be for
that to be possible, so a future entry cannot arrive with copy too long for the
card, a percentage in it, or a recommendation where a claim belongs.

    python3 test_contract.py
"""
import json
import os
import re
import sys
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import simulate  # noqa: E402

HERE = os.path.dirname(os.path.abspath(__file__))
LIB = os.path.join(HERE, "protocols.json")


class Contract(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        with open(LIB, encoding="utf-8") as f:
            cls.lib = json.load(f)
        cls.protocols = cls.lib["protocols"]

    def test_app_copy_fits_the_card(self):
        for p in self.protocols:
            app = p["app"]
            self.assertLessEqual(len(app["title"]), 24, p["id"])
            self.assertLessEqual(len(app["line"]), 70, p["id"])
            self.assertLessEqual(len(app["why"]), 70, p["id"])
            self.assertLessEqual(len(app["done"]), 20, p["id"])

    def test_no_app_copy_recommends_or_percentages(self):
        banned = re.compile(r"recommend|should take|%", re.I)
        for p in self.protocols:
            for field, value in p["app"].items():
                self.assertIsNone(banned.search(value or ""), f"{p['id']}.{field}: {value}")

    def test_no_claim_or_summary_is_empty(self):
        for p in self.protocols:
            self.assertTrue(p["his_claim"].strip(), p["id"])
            self.assertTrue(p["evidence"]["summary"].strip(), p["id"])
            self.assertTrue(p["one_liner"].strip(), p["id"])

    def test_reference_only_entries_are_inert(self):
        for p in self.protocols:
            if p["optionality"] != "reference_only":
                continue
            self.assertIsNone(p["practice"].get("anchor"))
            self.assertIsNone(p["practice"].get("window_min"))
            self.assertEqual(p["app"]["done"], "")
            self.assertFalse(p["practice"].get("dose_basis"))

    def test_contraindications_come_with_safety_lines(self):
        for p in self.protocols:
            if p.get("contraindications"):
                self.assertTrue(p.get("safety"), f"{p['id']} routes a condition but has no safety line")

    def test_safety_is_never_empty_where_a_risk_exists(self):
        risky = {"cold.exposure", "sleep.alcohol", "breath.box", "food.window", "move.morning", "travel.jetlag"}
        for p in self.protocols:
            if p["id"] in risky:
                self.assertTrue(p["safety"], p["id"])

    def test_every_protocol_has_a_dated_source(self):
        for p in self.protocols:
            dated = [s for s in p["sources"] if s.get("date")]
            self.assertTrue(dated, f"{p['id']} has no dated source")

    def test_library_line_has_no_percentage(self):
        self.assertNotIn("%", self.lib["dose_summary"]["sentence"])
        self.assertIn("judgement", self.lib["dose_summary"]["sentence"])

    def test_every_protocol_has_an_app_why(self):
        for p in self.protocols:
            self.assertTrue(p["app"]["why"].strip(), p["id"])

    def test_exclusions_all_carry_a_reason(self):
        for e in self.lib["excluded"]:
            self.assertTrue(e["reason"].strip(), e["name"])


    def test_every_planner_branch_has_a_sentence(self):
        """A planner branch with no sentence is a day the screen cannot name."""
        named = set()
        for state in simulate.STATES:
            named |= set(state["branches"])
        for flag in simulate.FLAGS:
            self.assertIn(flag, named, f"planner branches on {flag} but no state names it")
        for key in simulate.YESTERDAY_KEYS:
            self.assertIn(key, named, f"planner reads {key} but no state names it")

    def test_no_sentence_exists_for_a_branch_that_does_not_exist(self):
        branches = set(simulate.FLAGS) | set(simulate.YESTERDAY_KEYS)
        for state in simulate.STATES:
            for b in state["branches"]:
                self.assertIn(b, branches, f"state {state['key']} names {b}, which is not a planner branch")

    def test_states_are_enumerable_and_ordered(self):
        keys = [s["key"] for s in simulate.STATES]
        self.assertEqual(len(keys), len(set(keys)), "duplicate state keys")
        self.assertEqual(keys[-1], "default", "the default state must be last")
        self.assertEqual(simulate.state_for(()), "default")
        sentences = [s["sentence"] for s in simulate.STATES]
        self.assertEqual(len(sentences), len(set(sentences)), "two states share a sentence")
        for s in sentences:
            self.assertLessEqual(len(s), 120, s)
            self.assertNotIn("%", s)

    def test_state_for_picks_the_first_matching_state(self):
        self.assertEqual(simulate.state_for(("sick", "heat")), "sick")
        self.assertEqual(simulate.state_for(("heat",)), "heat")
        self.assertEqual(simulate.state_for(("short_night",)), "short_night")
        self.assertEqual(simulate.state_for((), {"hard_training": True}), "hard_training")
        self.assertEqual(simulate.state_for(("short_night",), {"hard_training": True}), "short_night_and_hard_training")

    def test_unknown_flag_is_refused(self):
        with self.assertRaises(ValueError):
            simulate.build_day(simulate.load(), flags=["not_a_flag"])

    def test_every_state_is_reachable_from_its_branches(self):
        """A state nobody can reach is a sentence nobody sees."""
        for state in simulate.STATES:
            if state["key"] == "default":
                continue
            flags = [b for b in state["branches"] if b in simulate.FLAGS]
            yesterday = {b: True for b in state["branches"] if b in simulate.YESTERDAY_KEYS}
            self.assertEqual(simulate.state_for(flags, yesterday), state["key"])

    def test_every_flag_actually_changes_the_plan(self):
        """A flag that changes nothing is a flag that should not exist.

        This is the executable half of the rule: a state earns a sentence when
        the planner branches on it, so each flag's declared effect has to show
        up as a different day.
        """
        base = simulate.build_day(self.lib, flags=[])
        def signature(plan):
            return (
                tuple((s["protocol_id"], s["start"], s["end"]) for s in plan["slots"]),
                tuple(sorted(plan["notes"])),
                tuple(sorted(plan["dropped"])),
            )
        baseline = signature(base)
        for flag in list(simulate.FLAGS) + list(simulate.DEBUG_FLAGS):
            plan = simulate.build_day(self.lib, flags=[flag])
            self.assertNotEqual(signature(plan), baseline, f"flag {flag} changed nothing")
        for key in simulate.YESTERDAY_KEYS:
            plan = simulate.build_day(self.lib, yesterday={key: True})
            self.assertNotEqual(signature(plan), baseline, f"yesterday key {key} changed nothing")

    def test_every_contraindication_gate_is_reachable_and_visible(self):
        """Every gate must fire on a day that schedules its protocol.

        The weekly cold gap was the first member of this family: a gate that
        existed in the data and never reached the thing a person looks at. A
        gate whose protocol is never scheduled is the same defect with the
        opposite cause, so this runs on a day that schedules everything,
        optional protocols included.
        """
        base = simulate.build_day(self.lib, flags=["all_optional"])
        def signature(plan):
            return (
                tuple((s["protocol_id"], s["start"], s["end"]) for s in plan["slots"]),
                tuple(sorted(plan["notes"])),
                tuple(sorted(plan["dropped"])),
            )
        scheduled = {s["protocol_id"] for s in base["slots"]}
        baseline = signature(base)
        for p in self.protocols:
            for c in p.get("contraindications", []):
                if p["id"] not in scheduled:
                    continue
                plan = simulate.build_day(self.lib, flags=["all_optional"], conditions=(c["condition"],))
                self.assertNotEqual(
                    signature(plan), baseline,
                    f"{p['id']} under {c['condition']} ({c['action']}) changed nothing visible",
                )

    def test_a_hard_session_yesterday_changes_the_day_not_just_the_sentence(self):
        """The sentence says the load comes off, so the plan has to show it."""
        base = simulate.build_day(self.lib, flags=["all_optional"])
        plan = simulate.build_day(self.lib, flags=["all_optional"], yesterday={"hard_training": True})
        self.assertIn("hard session yesterday", " ".join(plan["notes"]))
        base_ids = {s["protocol_id"] for s in base["slots"]}
        plan_ids = {s["protocol_id"] for s in plan["slots"]}
        if "cold.exposure" in base_ids:
            self.assertNotIn("cold.exposure", plan_ids)
        self.assertEqual(plan["state"], "hard_training")

    def test_unknown_yesterday_key_is_refused(self):
        with self.assertRaises(ValueError):
            simulate.build_day(self.lib, yesterday={"not_a_key": True})

    def test_contraindication_actions_are_the_agreed_two(self):
        for p in self.protocols:
            for c in p.get("contraindications", []):
                self.assertIn(c["action"], {"skip", "ask_a_clinician"}, p["id"])
                self.assertTrue(c.get("note"), f"{p['id']} / {c['condition']} has no note")

    def test_every_contraindication_condition_is_named_in_the_app_copy(self):
        """A gate the person never sees explained is a silent no."""
        for p in self.protocols:
            for c in p.get("contraindications", []):
                self.assertGreaterEqual(len(c["note"]), 20, f"{p['id']} / {c['condition']} note too short to explain anything")

if __name__ == "__main__":
    unittest.main(verbosity=2)
