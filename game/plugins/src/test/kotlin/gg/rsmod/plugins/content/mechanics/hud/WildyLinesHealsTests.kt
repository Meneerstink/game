package gg.rsmod.plugins.content.mechanics.hud

import gg.rsmod.game.model.hud.ClientHud
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** RUNELITE-PLUGINS-12/09 Wilderness Lines borders + 12/17 Status Bars heal table, server halves. */
class WildyLinesHealsTests {

    @Test
    fun `a multi square inside a single area gives its four borders`() {
        val size = 6
        // multi = x 2..3, z 1..3
        val grid = BooleanArray(size * size) { i -> (i % size) in 2..3 && (i / size) in 1..3 }
        val segs = WildyLines.segments(grid, size)
        assertEquals(listOf("h2.1.2", "h2.4.2", "v2.1.3", "v4.1.3"), segs)
    }

    @Test
    fun `a border beside a tile the map blocks itself is left out - the coast is no multi border`() {
        val size = 6
        // multi = x 2..3, z 1..3 as above; the sea = the column x 4 and the tile (2, 0)
        val grid = BooleanArray(size * size) { i -> (i % size) in 2..3 && (i / size) in 1..3 }
        val open = BooleanArray(size * size) { i -> (i % size) != 4 && i != 2 }
        assertEquals(listOf("h3.1.1", "h2.4.2", "v2.1.3"), WildyLines.segments(grid, size, open))
    }

    @Test
    fun `all single or all multi gives no borders but still a clearing message`() {
        assertTrue(WildyLines.segments(BooleanArray(16), 4).isEmpty())
        assertTrue(WildyLines.segments(BooleanArray(16) { true }, 4).isEmpty())
        assertEquals(listOf("multi|3200|3600|0|0|"), WildyLines.payloads(3200, 3600, 0, emptyList()))
    }

    @Test
    fun `spear area is every tile within five steps of multi like the donor's grown rectangles`() {
        val size = 13
        val grid = BooleanArray(size * size) { it == 6 + 6 * size }
        val spear = WildyLines.spear(grid, size)
        fun at(x: Int, z: Int) = spear[x + z * size]
        assertTrue(at(6, 6) && at(11, 6) && at(6, 1) && at(8, 9) && at(3, 4))
        assertTrue(!at(12, 6) && !at(9, 9) && !at(0, 0) && !at(6, 12))
    }

    @Test
    fun `long border lists are split under the hud limit with rising seq`() {
        val segs = (0 until 60).map { "h$it.$it.10" }
        val msgs = WildyLines.payloads(3000, 3500, 0, segs)
        assertTrue(msgs.size > 1)
        msgs.forEachIndexed { i, m ->
            assertTrue(m.length <= ClientHud.MAX_PAYLOAD, m)
            assertTrue(m.startsWith("multi|3000|3500|0|$i|"), m)
        }
        assertEquals(segs, msgs.flatMap { it.split("|", limit = 6)[5].split(",") })
    }

    @Test
    fun `heal table has the fixed foods and the level-based anglerfish`() {
        val pairs = StatusBarsHeals.pairs(99)
        assertTrue("385:20" in pairs, "shark heals 20") // Items.SHARK
        val angler = gg.rsmod.plugins.content.items.food.Foods.anglerfishHeal(99)
        assertTrue(pairs.any { it.endsWith(":$angler") })
        StatusBarsHeals.payloads(pairs).forEach { assertTrue(it.length <= ClientHud.MAX_PAYLOAD && it.startsWith("heal|"), it) }
        assertEquals(pairs, StatusBarsHeals.payloads(pairs).flatMap { it.removePrefix("heal|").split(",") })
    }
}
