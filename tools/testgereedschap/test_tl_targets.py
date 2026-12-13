import unittest

from tl_b import target_point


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


if __name__ == "__main__":
    unittest.main()
