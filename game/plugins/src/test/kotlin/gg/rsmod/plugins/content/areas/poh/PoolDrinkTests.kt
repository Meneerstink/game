package gg.rsmod.plugins.content.areas.poh

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** SPELER-20261225-18: OSRS Wiki "Ornate rejuvenation pool" - one step between two drinks, no drink in PvP combat. */
class PoolDrinkTests {
    @Test
    fun `the first drink is free`() = assertNull(PoolDrink.refusal(drankCycle = null, lastStepCycle = 0, sincePvpHit = null))

    @Test
    fun `a second drink on the same spot does nothing until he has moved`() {
        assertEquals("", PoolDrink.refusal(drankCycle = 100, lastStepCycle = 90, sincePvpHit = null))
        assertEquals("", PoolDrink.refusal(drankCycle = 100, lastStepCycle = 100, sincePvpHit = null), "the step that brought him to the pool")
        assertNull(PoolDrink.refusal(drankCycle = 100, lastStepCycle = 101, sincePvpHit = null))
    }

    @Test
    fun `not during a fight with a player`() {
        assertEquals(PoolDrink.IN_COMBAT, PoolDrink.refusal(drankCycle = null, lastStepCycle = 0, sincePvpHit = 3))
        assertNull(PoolDrink.refusal(drankCycle = null, lastStepCycle = 0, sincePvpHit = PoolDrink.PVP_CYCLES + 1))
    }
}
