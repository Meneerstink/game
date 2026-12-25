package gg.rsmod.plugins.content.items.jewellery

import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.EquipmentType

/**
 * Audit 25-12: one charge of a teleport jewel (glory, combat bracelet, games necklace, ring of wealth, skills necklace, burning
 * amulet). They took the item without looking whether it was still there: a jewel put away while its menu was open came back with one
 * charge less, and the skills necklace turned the last touched item into another one.
 */
object JewelleryCharge {
    /** Replaces [item] - worn in [worn], or in the inventory when that is null - by [next] (-1 = used up). False when it is not there. */
    fun spend(
        player: Player,
        item: Int,
        next: Int,
        worn: EquipmentType?,
    ): Boolean {
        val container = if (worn != null) player.equipment else player.inventory
        val slot = worn?.id ?: container.getItemIndex(item, skipAttrItems = false)
        if (slot < 0 || container[slot]?.id != item) return false
        if (next != item) container[slot] = if (next > -1) Item(next) else null
        return true
    }
}
