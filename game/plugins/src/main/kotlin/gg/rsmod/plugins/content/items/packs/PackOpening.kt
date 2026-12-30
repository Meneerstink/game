package gg.rsmod.plugins.content.items.packs

import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.ext.grantOrRefund
import gg.rsmod.plugins.api.ext.message

/** AUDIT-3012: a pack from a stack was taken and its contents lost with a full inventory; Open-all could also pass the largest stack there is. */
object PackOpening {
    /** Opens at most [wanted] packs; returns how many were opened. */
    fun open(player: Player, pack: PackData, wanted: Int): Int {
        val inventory = player.inventory
        val fits = (Int.MAX_VALUE - inventory.getItemCount(pack.content)) / pack.amount
        val opened = minOf(wanted, inventory.getItemCount(pack.pack), fits)
        if (opened < 1) {
            if (fits < 1) player.message("You can't carry any more of those.")
            return 0
        }
        if (!inventory.remove(pack.pack, opened, assureFullRemoval = true).hasSucceeded()) return 0
        return if (player.grantOrRefund(Item(pack.content, pack.amount * opened), listOf(Item(pack.pack, opened)))) opened else 0
    }
}
