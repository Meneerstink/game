import unittest

from tl_b import route_findings


class RouteTest(unittest.TestCase):
    def result(self, positions, *, target=(6, 0, 0), reach=1, shortest=5, settled=True, moving=False):
        samples = []
        for tick, (x, z) in enumerate(positions):
            goal = (target[0], target[1] + (tick % 2 if moving else 0), target[2])
            samples.append((tick, (x, z, 0), goal, 1, False))
        return route_findings(samples, 1, 1, reach, shortest, settled)

    def test_stalled_out_of_range(self):
        faults, _ = self.result([(0, 0)] * 4)
        self.assertIn("speler blijft staan", faults)
        self.assertIn("speler stopt buiten bereik: 6 > 1", faults)

    def test_loop_is_reported(self):
        faults, _ = self.result([(0, 0), (1, 0), (0, 0), (1, 0)])
        self.assertIn("speler loopt heen en weer (lus)", faults)

    def test_wall_detour_matches_a_real_route(self):
        positions = [(0, 0), (0, 1), (0, 2), (1, 2), (2, 2), (3, 2), (4, 2), (5, 1)]
        faults, summary = self.result(positions, shortest=7)
        self.assertEqual(faults, [])
        self.assertIn("7 stappen; kortste route 7", summary)

    def test_static_detour_and_moving_target(self):
        positions = [(0, 0), (0, 1), (0, 2), (1, 2), (2, 2), (3, 2), (4, 2), (5, 1)]
        faults, _ = self.result(positions, shortest=4)
        self.assertIn("omweg: 7 stappen, kortste route 4", faults)
        faults, summary = self.result(positions, shortest=4, moving=True)
        self.assertEqual(faults, [])
        self.assertIn("NPC bewoog ja", summary)

    def test_weapon_range_and_teleport(self):
        faults, summary = self.result([(0, 0), (1, 0), (300, 300)], reach=5, shortest=1)
        self.assertEqual(faults, [])
        self.assertIn("eindafstand 5; bereik 5", summary)
