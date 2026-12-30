package gg.rsmod.plugins.content.skills.thieving

import gg.rsmod.plugins.content.skills.thieving.stalls.StallTarget
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Audit 30-12: the market stalls against the table of the OSRS Wiki ("Stall", rebalanced 8 May 2024): level, experience, restock ticks. */
class StallTargetTests {
    @Test
    fun `every stall gives the experience of OSRS and is full again as fast`() {
        val osrs =
            mapOf(
                StallTarget.VegetableStall to Triple(2, 10.0, 2),
                StallTarget.BakerStall to Triple(5, 16.0, 4),
                StallTarget.TeaStall to Triple(5, 16.0, 4),
                StallTarget.MonkeyFoodStall to Triple(5, 16.0, 6),
                StallTarget.CraftingStall to Triple(5, 20.0, 8),
                StallTarget.MonkeyGeneralStall to Triple(5, 25.0, 8),
                StallTarget.SilkStall to Triple(20, 24.0, 8),
                StallTarget.WineStall to Triple(22, 27.0, 8),
                StallTarget.FruitStall to Triple(25, 28.5, 2),
                StallTarget.SeedStall to Triple(27, 10.0, 4),
                StallTarget.FurStall to Triple(35, 45.0, 12),
                StallTarget.FishStall to Triple(42, 42.0, 12),
                StallTarget.CrossbowStall to Triple(49, 52.0, 8),
                StallTarget.SilverStall to Triple(50, 205.0, 32),
                StallTarget.SpiceStall to Triple(65, 92.0, 10),
                StallTarget.MagicStall to Triple(65, 90.0, 12),
                StallTarget.ScimitarStall to Triple(65, 210.0, 32),
                StallTarget.GemStall to Triple(75, 408.0, 100),
            )
        osrs.forEach { (stall, want) -> assertEquals(want, Triple(stall.level, stall.xp, stall.respawnTicks), stall.name) }
        assertEquals(StallTarget.values().toSet() - StallTarget.WallSafe, osrs.keys)
    }

    @Test
    fun `the market of Ardougne is watched and that of Ape Atoll is not`() {
        listOf(StallTarget.BakerStall, StallTarget.SilkStall, StallTarget.FurStall, StallTarget.SilverStall, StallTarget.SpiceStall, StallTarget.GemStall)
            .forEach { assertTrue(it.guards.isNotEmpty(), it.name) }
        listOf(StallTarget.MagicStall, StallTarget.ScimitarStall, StallTarget.CraftingStall).forEach { assertTrue(it.guards.isEmpty(), it.name) }
    }
}
