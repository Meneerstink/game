package gg.rsmod.plugins.content.skills

import gg.rsmod.plugins.content.skills.hunter.Falconry
import gg.rsmod.plugins.content.skills.hunter.HunterCreatures
import gg.rsmod.plugins.content.skills.hunter.Impling
import gg.rsmod.plugins.content.skills.mining.RockType
import gg.rsmod.plugins.content.skills.woodcutting.TreeType
import kotlin.test.Test
import kotlin.test.assertEquals

/** Low and high end (out of 256) of the "Skilling success chart" of each OSRS Wiki page, read on 31-12-2026. */
class WikiSuccessChartsTests {
    @Test
    fun `ores are mined at the chance of their wiki chart`() {
        val wiki =
            mapOf(
                RockType.CLAY to (128 to 400), RockType.COPPER to (100 to 350), RockType.TIN to (100 to 350), RockType.BLURITE to (90 to 350),
                RockType.LIMESTONE to (95 to 350), RockType.IRON to (96 to 350), RockType.SILVER to (25 to 200), RockType.COAL to (16 to 100),
                RockType.GOLD to (7 to 75), RockType.GEM to (28 to 70), RockType.MITHRIL to (4 to 50), RockType.ADAMANTITE to (2 to 25), RockType.RUNITE to (1 to 18),
            )
        assertEquals(wiki, wiki.keys.associateWith { it.lowChance to it.highChance })
    }

    @Test
    fun `trees are cut at the bronze chance of their wiki chart`() {
        val wiki =
            mapOf(
                TreeType.TREE to (64 to 200), TreeType.OAK to (32 to 100), TreeType.WILLOW to (16 to 50), TreeType.TEAK to (15 to 46),
                TreeType.MAPLE to (8 to 25), TreeType.MAHOGANY to (8 to 25), TreeType.YEW to (4 to 12), TreeType.MAGIC to (2 to 6), TreeType.REDWOOD to (2 to 6),
            )
        assertEquals(wiki, wiki.keys.associateWith { it.lowChance to it.highChance })
    }

    @Test
    fun `kebbits and implings are caught at the chance of their wiki chart`() {
        val traps = HunterCreatures.ALL.associate { it.name to (it.low to it.high) }
        assertEquals(listOf(29 to 385, -220 to 1037, -70 to 331, -434 to 820), listOf("Wild", "Barb-tailed", "Prickly", "Sabre-toothed").map { traps.getValue("$it kebbit") })
        assertEquals(listOf(26 to 310, 0 to 253, 0 to 205), Falconry.Catch.values().map { it.low to it.high })
        assertEquals(79 to 402, Impling.chanceRange(17, plainNet = true))
        assertEquals(25 to 145, Impling.chanceRange(83, plainNet = false))
        assertEquals(10 to 151, Impling.chanceRange(76, plainNet = true)) // Pirate impling, 667 only
    }
}
