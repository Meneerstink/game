package gg.rsmod.plugins.content.areas.digsite

import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.testutil.BacklogBundleWorld
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class IdentifyDigsiteLiquidTests {
    @Test
    fun `only unidentified samples change in place even in a full inventory`() {
        val inventory = BacklogBundleWorld.player().inventory
        for (slot in 0 until inventory.capacity) inventory[slot] = Item(Items.VIAL)
        inventory[3] = Item(Items.UNIDENTIFIED_LIQUID)
        inventory[10] = Item(Items.UNIDENTIFIED_LIQUID)
        inventory[20] = Item(Items.NITROGLYCERIN)

        assertTrue(IdentifyDigsiteLiquid.identify(inventory))
        val identified = inventory.items.mapIndexedNotNull { slot, item -> slot.takeIf { item?.id == Items.NITROGLYCERIN } }
        assertEquals(listOf(3, 10, 20), identified)
        assertEquals(25, inventory.getItemCount(Items.VIAL))
        assertEquals(0, inventory.getItemCount(Items.UNIDENTIFIED_LIQUID))
        assertFalse(IdentifyDigsiteLiquid.identify(inventory))
        assertEquals(3, inventory.getItemCount(Items.NITROGLYCERIN))
    }
}
