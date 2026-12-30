package gg.rsmod.plugins.content.areas.draynor

import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Items

/** Aggie's dyes (OSRS Wiki "Aggie"): three redberries, two onions or two woad leaves and five coins for a bottle. */
object AggieDyes {
    const val PRICE = 5

    /** Takes [amount] of [ingredient] and the coins and gives the [dye]; the ingredients leave room for it. False when something is missing by now. */
    fun trade(player: Player, ingredient: Int, amount: Int, dye: Int): Boolean {
        val inventory = player.inventory
        if (inventory.getItemCount(ingredient) < amount || inventory.getItemCount(Items.COINS_995) < PRICE) return false
        inventory.remove(ingredient, amount, assureFullRemoval = true)
        inventory.remove(Items.COINS_995, PRICE, assureFullRemoval = true)
        inventory.add(dye)
        return true
    }
}
