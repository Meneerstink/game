package gg.rsmod.game.sync

import gg.rsmod.game.sync.task.NearbyGrid
import kotlin.math.abs
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class NearbyGridTests {
    private class At(val x: Int, val z: Int)

    @Test
    fun `finds exactly who a full pass over the world finds, in the same order`() {
        val random = Random(1)
        val entries = Array(20_000) { i -> if (i % 7 == 0) null else At(random.nextInt(3000, 3400), random.nextInt(3000, 3400)) }
        val grid = NearbyGrid(entries, { it.x }, { it.z })
        repeat(300) {
            val x = random.nextInt(2980, 3420)
            val z = random.nextInt(2980, 3420)
            for (radius in listOf(15, 32)) {
                fun within(i: Int) = entries[i]?.let { abs(it.x - x) <= radius && abs(it.z - z) <= radius } == true
                assertEquals(entries.indices.filter(::within), grid.near(x, z, radius).filter(::within))
            }
        }
    }

    @Test
    fun `an empty corner of the world costs nothing`() {
        val grid = NearbyGrid(arrayOf(At(100, 100), null), { it.x }, { it.z })
        assertTrue(grid.near(6000, 9000, 15).isEmpty())
        assertTrue(grid.near(0, 0, 15).isEmpty())
        assertEquals(listOf(0), grid.near(110, 110, 15).toList())
    }
}
