package gg.rsmod.game.model

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NpcAggressionToleranceTests {
    @Test
    fun `standing still for ten minutes makes the player tolerant`() {
        val tolerance = NpcAggressionTolerance()
        val start = Tile(3200, 3200)
        tolerance.update(start, 5_000)
        tolerance.update(start, 5_999)
        assertTrue(tolerance.allowsAggression(5_999, 1_000))
        assertFalse(tolerance.allowsAggression(6_000, 1_000))
    }

    @Test
    fun `leaving both areas resets tolerance and replaces the oldest centre`() {
        val tolerance = NpcAggressionTolerance()
        tolerance.update(Tile(3200, 3200), 0)
        tolerance.update(Tile(3211, 3200), 10)

        // The diagonal corner of the first square still counts, even outside the second square.
        tolerance.update(Tile(3190, 3210), 1_010)
        assertFalse(tolerance.allowsAggression(1_010, 1_000))

        tolerance.update(Tile(3222, 3200), 1_011)
        assertTrue(tolerance.allowsAggression(1_011, 1_000))
        tolerance.update(Tile(3200, 3200), 2_011)
        assertTrue(tolerance.allowsAggression(2_011, 1_000), "the oldest square must have been discarded")
    }

    @Test
    fun `always and never aggressive NPCs ignore the tolerance timer`() {
        val tolerance = NpcAggressionTolerance()
        tolerance.update(Tile(3200, 3200), 500)
        assertFalse(tolerance.allowsAggression(500, Int.MIN_VALUE))
        assertTrue(tolerance.allowsAggression(5_000, Int.MAX_VALUE))
    }
}
