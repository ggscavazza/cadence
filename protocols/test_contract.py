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
import unittest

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


if __name__ == "__main__":
    unittest.main(verbosity=2)
