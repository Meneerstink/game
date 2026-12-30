package gg.rsmod.plugins.content.mechanics.run

import kotlin.math.ceil
import kotlin.test.Test
import kotlin.test.assertEquals

/** Audit 30-12: the running times of the OSRS Wiki page "Energy". */
class RunEnergyOsrsTests {
    private fun ticks(agility: Int, weight: Double) = ceil(100 / RunEnergy.drainPerTick(agility, weight)).toInt()

    @Test
    fun `a full bar lasts 170 ticks at level 1 and 250 at level 99 without weight`() {
        assertEquals(170, ticks(1, 0.0))
        assertEquals(250, ticks(99, 0.0))
        assertEquals(250, ticks(99, -20.0))
    }

    @Test
    fun `weight counts up to 64 kilograms`() {
        assertEquals(0.85, RunEnergy.drainPerTick(99, 64.0))
        assertEquals(0.85, RunEnergy.drainPerTick(99, 200.0))
        assertEquals(0.60, RunEnergy.drainPerTick(99, 30.0))
    }

    @Test
    fun `energy comes back with the agility level`() {
        assertEquals(0.15, RunEnergy.recoverPerTick(1))
        assertEquals(0.24, RunEnergy.recoverPerTick(99))
    }
}
