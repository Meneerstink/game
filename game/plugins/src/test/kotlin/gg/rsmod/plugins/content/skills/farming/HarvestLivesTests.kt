package gg.rsmod.plugins.content.skills.farming

import gg.rsmod.plugins.content.skills.farming.data.Seed
import gg.rsmod.plugins.content.skills.farming.data.SeedType
import gg.rsmod.plugins.content.skills.farming.logic.handler.HarvestingHandler
import kotlin.test.Test
import kotlin.test.assertEquals

/** OSRS Wiki "Farming" (Variable crop yield) and the calculators on the seed pages: low at level 1, high at level 99, out of 256. */
class HarvestLivesTests {
    private fun slots(
        seed: Seed,
        level: Int,
    ) = HarvestingHandler.saveSlots(seed.harvest.minLiveSaveBaseSlots, seed.harvest.maxLiveSaveBaseSlots, level)

    @Test
    fun `the chance to save a harvest life is a straight line from level 1 to 99`() {
        assertEquals(53, slots(Seed.Guam, 50)) // Mod Kieren: "roughly 53/255"
        assertEquals(64, slots(Seed.Irit, 50)) // "roughly 63/255"
        assertEquals(113, slots(Seed.Asgarnian, 8)) // the Wiki: 44.1% at level 8
        assertEquals(181, slots(Seed.Asgarnian, 99)) // the Wiki: 70.7% at level 99
    }

    @Test
    fun `every herb yields the same at level 99 and every vegetable has its own start`() {
        val herbs = Seed.values().filter { it.seedType == SeedType.Herb }
        assertEquals(setOf(81), herbs.map { slots(it, 99) }.toSet())
        assertEquals(
            listOf(101, 105, 107, 112, 88, 103, 126),
            listOf(Seed.Potato, Seed.Onion, Seed.Cabbage, Seed.Tomato, Seed.Sweetcorn, Seed.Strawberry, Seed.Watermelon).map { it.harvest.minLiveSaveBaseSlots },
        )
    }
}
