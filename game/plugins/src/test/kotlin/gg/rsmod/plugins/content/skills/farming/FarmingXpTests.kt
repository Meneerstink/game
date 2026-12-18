package gg.rsmod.plugins.content.skills.farming

import gg.rsmod.plugins.content.skills.farming.data.Seed
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * DONORS-HERCONTROLE-ALLES-1712: farming xp = OSRS Wiki (Farming info) = friendscape FarmingTables.kt.
 * Every fruit tree used to pay the apple tree's 1199.5 check-health xp.
 */
class FarmingXpTests {
    @Test
    fun `fruit trees pay their own OSRS check-health xp`() {
        val expected = mapOf(
            Seed.Apple to 1199.5,
            Seed.Banana to 1750.5,
            Seed.Orange to 2470.2,
            Seed.Curry to 2906.9,
            Seed.Pineapple to 4605.0,
            Seed.Papaya to 6146.6,
            Seed.Palm to 10150.1,
        )
        expected.forEach { (seed, xp) -> assertEquals(xp, seed.harvest.healthCheckXp, seed.name) }
        assertEquals(13.5, Seed.Orange.harvest.harvestXp)
    }

    @Test
    fun `ranarr and lantadyme plant xp follow OSRS`() {
        assertEquals(26.5, Seed.Ranarr.plant.plantXp)
        assertEquals(134.5, Seed.Lantadyme.plant.plantXp)
    }
}
