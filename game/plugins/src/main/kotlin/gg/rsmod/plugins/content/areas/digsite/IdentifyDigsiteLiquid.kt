package gg.rsmod.plugins.content.areas.digsite

import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.cfg.Items

object IdentifyDigsiteLiquid {
    /** The 667 Identify-liquid option applies the expert's existing identification to every carried sample. */
    fun identify(inventory: ItemContainer): Boolean {
        var found = false
        for (slot in 0 until inventory.capacity) {
            val sample = inventory[slot] ?: continue
            if (sample.id != Items.UNIDENTIFIED_LIQUID) continue
            inventory[slot] = Item(Items.NITROGLYCERIN, sample.amount).copyAttr(sample)
            found = true
        }
        return found
    }
}
