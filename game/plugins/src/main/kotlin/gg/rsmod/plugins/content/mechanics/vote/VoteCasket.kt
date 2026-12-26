package gg.rsmod.plugins.content.mechanics.vote

import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.message

/**
 * TIERS-2612 (owner 2026-12-26: "500k in de vote casket + een unieke item waar we later nog uitzoeken"): what a vote gives, instead of the
 * 1,000,000 coins of 2026-10-10. The unique item is not chosen yet, so it holds the coins only.
 *
 * The item is an unused 2011 "Casket (hard)" (2748), renamed and made stackable by VoteCasketTool; untradeable (items.yml).
 */
object VoteCasket {
    const val ITEM = Items.CASKET_HARD_2748
    const val COINS = 500_000

    fun open(
        player: Player,
        slot: Int,
    ): Boolean {
        if (player.inventory[slot]?.id != ITEM) return false
        // The coins first: a full backpack or coin stack keeps the casket. A last casket frees its own slot for them.
        val lastOne = player.inventory[slot]!!.amount == 1
        if (lastOne) player.inventory.remove(ITEM, 1, assureFullRemoval = true, beginSlot = slot)
        if (!player.inventory.add(Items.COINS_995, COINS, assureFullInsertion = true).hasSucceeded()) {
            if (lastOne) player.inventory.add(ITEM, 1, beginSlot = slot)
            player.message("You don't have enough room for the coins in your backpack.")
            return false
        }
        if (!lastOne) player.inventory.remove(ITEM, 1, assureFullRemoval = true, beginSlot = slot)
        player.message("You open the vote casket and find ${"%,d".format(java.util.Locale.US, COINS)} coins!")
        return true
    }
}
