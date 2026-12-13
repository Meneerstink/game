import hashlib
import unittest
from pathlib import Path
from tempfile import TemporaryDirectory

from unittest.mock import patch

from tl_b import FIXED_COMMENT, SCENARIOS, LogWatch, activity_summary, button_options, expect_sound, fixed_issue, osrs_layout, target_point, unexpected_noop, window_findings


def widget(comp, **changes):
    row = {
        "if": 42, "comp": comp, "slot": -1, "type": 4,
        "x": 10, "y": 20, "w": 40, "h": 12, "clip": [10, 20, 50, 32],
        "text": "Settings", "item": -1, "itemName": "", "click": True, "block": False,
    }
    return row | changes


class TargetRulesTest(unittest.TestCase):
    def test_artwork_inside_button_is_not_a_cover(self):
        button = widget(2, layer=-1)
        background = widget(3, click=False, layer=42 * 65536 + 2)
        painted = widget(3, slot=0, layer=42 * 65536 + 3, click=False, block=True)
        self.assertEqual(target_point([button, background, painted], "knop", (42, 2, None))[0], button)
        with self.assertRaisesRegex(ValueError, "bedekt"):
            target_point([button, background, painted | {"intercept": True}], "knop", (42, 2, None))

    def test_activity_uses_numbered_server_events(self):
        events = ["5:c12 areasound 12 at=1,2", "6:c13 self anim id=4; gfx id=8", "7:c14 msg type=0 'Hello'"]
        with patch("tl_b.sound_names", return_value=({127: "BOOM"}, {12: 127})):
            self.assertEqual(activity_summary(7, events), "areasound 12 (BOOM) | animatie 4 | gfx 8 | chat Hello")

    def test_sound_assertions_distinguish_silence_from_missing_stream(self):
        with patch("tl_b.events", return_value=(7, ["7:c14 sound 11122 loops=1 delay=0"])):
            self.assertTrue(expect_sound("teamtest1", "11122", 0, 0)[0])
            self.assertFalse(expect_sound("teamtest1", "geen", 0, 0)[0])
        with patch("tl_b.events", return_value=(None, ["offline"])):
            self.assertFalse(expect_sound("teamtest1", "geen", 0, 0)[0])

    def test_hidden_or_missing_is_refused(self):
        with self.assertRaisesRegex(ValueError, "verborgen"):
            target_point([widget(2)], "knop", (42, 3, None))

    def test_partially_clipped_is_refused(self):
        with self.assertRaisesRegex(ValueError, "afgeknipt"):
            target_point([widget(2, clipped=True)], "tekst", "Settings")


class WindowRulesTest(unittest.TestCase):
    def test_sweep_lists_each_visible_option_but_marks_unsafe_ones(self):
        row = widget(7, ops=["Filter", "High Level Alchemy", "Sell-10", "Confirm"], opBase="", clipped=False)
        duplicate = row | {"ops": ["Filter"]}
        clipped = row | {"comp": 8, "clipped": True}
        self.assertEqual([(option, skip) for _, option, skip in button_options([row, duplicate, clipped], 42)],
                         [("Filter", False), ("High Level Alchemy", True), ("Sell-10", True), ("Confirm", True)])

    def test_osrs_layout_centers_relative_to_parent_and_skips_hidden_children(self):
        root = {"id": 0, "parent": -1, "type": 0, "x": 0, "y": 0, "w": 120, "h": 80, "xmode": 1, "ymode": 1}
        child = {"id": 1, "parent": 0, "type": 4, "x": 4, "y": 6, "w": 60, "h": 12, "ymode": 2}
        hidden = child | {"id": 2, "hidden": True}
        nested = child | {"id": 3, "parent": 2}
        visible, skipped = osrs_layout([root, child, hidden, nested], (200, 120))
        self.assertEqual([(row["id"], row["x"], row["y"]) for row in visible], [(0, 40, 20), (1, 44, 82)])
        self.assertEqual(skipped, 0)

    def test_detects_text_overflow_and_overlap(self):
        first = widget(2, layer=42 * 65536, item=-1, click=False)
        second = widget(3, layer=42 * 65536, item=-1, click=False)
        line = {"kind": "text", "if": 42, "slot": -1, "needed": [43, 13],
                "actualLines": 1, "fitsLines": 1, "lines": [[10, 20, 53, 33]]}
        rows = [first, second, line | {"comp": 2, "text": "Value"},
                line | {"comp": 3, "text": "Coins", "needed": [20, 10], "lines": [[30, 20, 50, 30]]}]
        findings = window_findings(rows, 42)
        self.assertEqual(len(findings), 2)
        self.assertIn("tekst past niet", findings[0])
        self.assertIn("tekst overlapt", findings[1])

    def test_centered_window_with_an_uncovered_button_has_no_findings(self):
        root = widget(0, layer=-1, type=0, click=False, x=10, y=10, w=180, h=100, host=[0, 0, 200, 120])
        button = widget(2, layer=42 * 65536, ops=["Close"], clipped=False)
        self.assertEqual(window_findings([root, button], 42), [])
        self.assertIn("knop bedekt", "\n".join(window_findings([root, button, widget(5, layer=-1, block=True, click=False)], 42)))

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
