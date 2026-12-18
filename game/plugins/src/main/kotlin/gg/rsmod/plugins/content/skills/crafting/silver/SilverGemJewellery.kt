package gg.rsmod.plugins.content.skills.crafting.silver

import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.TaskPriority
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.produceItemBox

/**
 * ZILVER-EDELSTEEN-SIERADEN 18-12: OSRS opal/jade/topaz silver jewellery. OSRS makes them in the silver_crafting window
 * (silver bar on a furnace, Zenyte-NR CraftingDefinitions.java:277-288); the 667 silver window 438 has no slot for them, so
 * until that window is ported a player carrying a silver bar, one of the gems and the matching jewellery mould gets a
 * make-X menu of what he can cast instead of window 438. Without such a gem + mould nothing changes.
 */
object SilverGemJewellery {
    /** At most 10 products fit the make-X menu; 12 only when all three gems and all four moulds are carried. */
    private const val MENU_SLOTS = 10

    fun craftable(player: Player): List<SilverData> {
        val inventory = player.inventory
        if (!inventory.contains(Items.SILVER_BAR)) return emptyList()
        return SilverData.gemRows
            .filter { data -> inventory.contains(data.mould.id) && data.extraItems.orEmpty().all { inventory.contains(it) } }
            .sortedBy { it.levelRequired }
            .take(MENU_SLOTS)
    }

    /** Opens the gem jewellery menu when [craftable] is not empty; returns false so the caller opens window 438. */
    fun tryOpen(player: Player): Boolean {
        val products = craftable(player)
        if (products.isEmpty()) return false
        player.queue {
            produceItemBox(
                *products.map { it.resultItem.id }.toIntArray(),
                maxItems = player.inventory.getItemCount(Items.SILVER_BAR),
            ) { item, amount ->
                val crafter: Player = this
                val data = products.firstOrNull { it.resultItem.id == item }
                if (data != null) crafter.queue(TaskPriority.STRONG) { SilverAction.craftSilver(this, crafter, data, amount) }
            }
        }
        return true
    }
}
