import hashlib
import unittest
from pathlib import Path
from tempfile import TemporaryDirectory

from tl_b import FIXED_COMMENT, SCENARIOS, LogWatch, fixed_issue, target_point, unexpected_noop


def widget(comp, **changes):
    row = {
        "if": 42, "comp": comp, "slot": -1, "type": 4,
        "x": 10, "y": 20, "w": 40, "h": 12, "clip": [10, 20, 50, 32],
        "text": "Settings", "item": -1, "itemName": "", "click": True, "block": False,
    }
    return row | changes


class TargetRulesTest(unittest.TestCase):
    def test_hidden_or_missing_is_refused(self):
        with self.assertRaisesRegex(ValueError, "verborgen"):
            target_point([widget(2)], "knop", (42, 3, None))

    def test_partially_clipped_is_refused(self):
        with self.assertRaisesRegex(ValueError, "afgeknipt"):
            target_point([widget(2, clipped=True)], "tekst", "Settings")

    def test_covered_is_refused(self):
        with self.assertRaisesRegex(ValueError, "bedekt door 42:3:-1"):
            target_point([widget(2), widget(3, block=True)], "knop", (42, 2, None))

    def test_duplicate_text_ignores_colour_and_case(self):
        with self.assertRaisesRegex(ValueError, "2 keer"):
            target_point([widget(2), widget(3, text="<col=FFFFFF>SETTINGS</col>")], "tekst", "Settings")

    def test_explicit_slot_disambiguates_item(self):
        rows = [widget(2, slot=1, item=995), widget(2, slot=2, x=60, clip=[60, 20, 100, 32], item=995)]
        row, point = target_point(rows, "knop", (42, 2, 2))
        self.assertEqual((row["slot"], point), (2, (80, 26)))


class FailureRulesTest(unittest.TestCase):
    def test_only_a_new_exception_fails(self):
        with TemporaryDirectory() as temp:
            log = Path(temp, "client.log")
            log.write_text("java.lang.IllegalStateException: old\n", encoding="utf-8")
            watch = LogWatch([log])
            self.assertIsNone(watch.read())
            with log.open("a", encoding="utf-8") as output:
                output.write("java.lang.IllegalArgumentException: new\n")
            self.assertEqual(watch.read(), "client.log: java.lang.IllegalArgumentException")
            self.assertIsNone(watch.read())

    def test_noop_must_be_explicitly_expected(self):
        event = ["22 msg type=0 'Nothing interesting happens.'"]
        self.assertTrue(unexpected_noop("event:msg", event))
        self.assertTrue(unexpected_noop("noevent:Nothing interesting happens", event))
        self.assertFalse(unexpected_noop("event:Nothing interesting happens", event))


class FixedCoordinateRulesTest(unittest.TestCase):
    def test_existing_script_can_run_until_it_changes(self):
        fixed = "KLIK spel 688 485"
        digest = hashlib.sha256(fixed.encode("utf-8")).hexdigest()
        path = SCENARIOS / "voorbeeld.txt"
        self.assertIsNone(fixed_issue(path, [fixed], {"voorbeeld.txt": digest}))
        self.assertIn("voorbeeld.txt:1", fixed_issue(path, [fixed, "WACHT 1"], {"voorbeeld.txt": digest}))

    def test_new_fixed_click_needs_a_reason(self):
        fixed = "KLIK spel 688 485 | event:ifopen"
        self.assertIsNotNone(fixed_issue("nieuw.txt", [fixed + " # vast:"], {}))
        annotated = fixed + " # vast: screenshotkalibratie"
        self.assertIsNone(fixed_issue("nieuw.txt", [annotated], {}))
        self.assertEqual(FIXED_COMMENT.sub("", annotated), fixed)


if __name__ == "__main__":
    unittest.main()
