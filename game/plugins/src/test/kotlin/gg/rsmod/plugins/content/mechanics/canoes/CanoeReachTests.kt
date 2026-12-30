package gg.rsmod.plugins.content.mechanics.canoes

import kotlin.test.Test
import kotlin.test.assertEquals

/** Audit 30-12: the server never checked which places a canoe reaches; OSRS Wiki "Canoe": 1, 2 or 3 stops, and only a waka gets to the Wilderness. */
class CanoeReachTests {
    private fun from(canoe: Canoe, station: Int) = (0..4).filter { CanoeUtils.reaches(canoe, station, it) }

    @Test fun `each canoe goes one stop further and only a waka reaches the Wilderness`() {
        assertEquals(listOf(1), from(Canoe.LOG, 0))
        assertEquals(listOf(1, 2), from(Canoe.DUGOUT, 0))
        assertEquals(listOf(1, 2, 3), from(Canoe.STABLE_DUGOUT, 0))
        assertEquals(listOf(1, 2, 3, 4), from(Canoe.WAKA, 0))
        assertEquals(listOf(2), from(Canoe.LOG, 3))
        assertEquals(listOf(0, 1, 2, 4), from(Canoe.WAKA, 3))
    }
}
