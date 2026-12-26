package gg.rsmod.plugins.content.mechanics.removed

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.mechanics.exchange.GrandExchangeInterface
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** GE-REWARDS-2612 (owner 26-12): the reward items are off the Grand Exchange; copies players hold are not taken. */
class RewardOnlyItemsTests {
    private fun tradeable(id: Int) = ItemDef(id).apply { tradeable = true }

    @Test
    fun `the GE refuses every reward item, noted forms too, and its search does not list them`() {
        listOf(Items.SARADOMIN_BOW, Items.GUTHIX_BOW, Items.ZAMORAK_BOW, 20763, 20765, 20769, 20771, 20929, 20980, 21052, 21116, 21188, 21897, 22017, 22047, 22137, 22314)
            .forEach { assertTrue(it in RewardOnlyItems.IDS, "$it in the set") }
        RewardOnlyItems.IDS.forEach { id ->
            assertFalse(GrandExchangeInterface.exchangeable(tradeable(id)), "$id still exchangeable")
            assertTrue(id in RemovedItems.geHiddenIds, "$id still in the GE search")
            val noted = ItemDef(id + 1).apply { tradeable = true; noteTemplateId = 799; noteLinkId = id }
            assertTrue(RemovedItems.isExchangeBlocked(noted), "noted $id")
        }
    }

    @Test
    fun `held copies stay and other gear stays on the GE`() {
        RewardOnlyItems.IDS.forEach { assertFalse(RemovedItems.isUnobtainable(tradeable(it)), "$it would be purged at login") }
        listOf(Items.MAGIC_SHORTBOW, Items.DARK_BOW, Items.TWISTED_BOW, Items.ABYSSAL_WHIP, Items.INFINITY_TOP)
            .forEach { assertTrue(GrandExchangeInterface.exchangeable(tradeable(it)), "$it must stay on the GE") }
    }
}
