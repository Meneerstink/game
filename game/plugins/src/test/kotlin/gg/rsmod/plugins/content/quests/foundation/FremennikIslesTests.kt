package gg.rsmod.plugins.content.quests.foundation

import gg.rsmod.game.model.collision.Landing
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.quests.foundation.bracket.FremennikIsles
import gg.rsmod.plugins.content.quests.foundation.bracket.FremennikIslesTasks
import gg.rsmod.plugins.content.quests.foundation.bracket.TROLL_KING_LAIR
import gg.rsmod.plugins.testutil.RealMapWorld
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FremennikIslesTests {
    @Test
    fun `the progress follows the saved steps and every step has one`() {
        val steps = FremennikIsles.Progress.values().map { it.step }
        assertEquals(steps.sorted(), steps)
        assertEquals((1..FremennikIsles.steps.size).toList(), steps.distinct())
    }

    @Test
    fun `the ore order follows the Mining level`() {
        assertEquals(Items.TIN_ORE to 8, FremennikIslesTasks.orderFor(1))
        assertEquals(Items.COAL to 7, FremennikIslesTasks.orderFor(54))
        assertEquals(Items.MITHRIL_ORE to 6, FremennikIslesTasks.orderFor(55))
    }

    @Test
    fun `the window tax fills the bag`() {
        assertEquals(29_000, FremennikIslesTasks.WINDOW_TAX.values.sum())
        assertEquals(
            listOf(Items.EMPTY_TAX_BAG, Items.LIGHT_TAX_BAG, Items.NORMAL_TAX_BAG, Items.HEFTY_TAX_BAG, Items.BULGING_TAXBAG),
            listOf(0, 5_000, 10_000, 20_000, 29_000).map { FremennikIslesTasks.bagFor(it) },
        )
    }

    @Test
    fun `the troll cave is open ground from the entrance to the king`() {
        val collision = RealMapWorld.world.collision
        assertTrue(FremennikIslesTasks.BRIDGE_NORTH in Landing.pocket(collision, FremennikIslesTasks.CAVE_LANDING, 4000), "entrance to the bridge")
        val lair = Landing.pocket(collision, FremennikIslesTasks.BRIDGE_SOUTH, 4000)
        assertTrue(TROLL_KING_LAIR in lair, "bridge to the king")
        assertTrue(FremennikIslesTasks.RUNITE_WEST in lair, "king to the second bridge")
    }
}
