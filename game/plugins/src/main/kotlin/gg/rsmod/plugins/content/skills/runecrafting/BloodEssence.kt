package gg.rsmod.plugins.content.skills.runecrafting

import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.item.ItemAttribute.CHARGES
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.playSound

object BloodEssence {
    const val INACTIVE = 24738
    const val ACTIVE = 24739
    private const val MAX_CHARGES = 1000
    private const val ACTIVATE_SOUND = 146

    fun activate(player: Player, slot: Int) {
        val inventory = player.inventory
        val inactive = inventory[slot]?.takeIf { it.id == INACTIVE } ?: return
        if (inventory.contains(ACTIVE) || player.bank.contains(ACTIVE)) {
            player.message("You can only have one active blood essence at a time.")
            return
        }
        val destination = if (inactive.amount == 1) slot else inventory.nextFreeSlot
        if (destination == -1) {
            player.message("You need a free inventory slot to activate the blood essence.")
            return
        }
        if (destination != slot) inventory[slot] = Item(inactive, inactive.amount - 1)
        inventory[destination] = Item(ACTIVE).putAttr(CHARGES, MAX_CHARGES)
        player.playSound(ACTIVATE_SOUND)
        player.message("You activate the blood essence.")
    }

    fun check(player: Player, slot: Int) {
        val active = player.inventory[slot]?.takeIf { it.id == ACTIVE } ?: return
        player.message("Your blood essence has ${charges(active)} charges remaining.")
    }

    fun grantBonus(player: Player, essenceUsed: Int, succeeds: () -> Boolean = { player.world.random(1) == 0 }) {
        val inventory = player.inventory
        val slot = inventory.items.indexOfFirst { it?.id == ACTIVE }
        val active = inventory[slot] ?: return
        val charges = charges(active)
        if (charges == 0) return

        val bonus = RunecraftAction.combinationSuccesses(essenceUsed, succeeds).coerceAtMost(charges)
        if (bonus == 0) return
        val granted = inventory.add(Items.BLOOD_RUNE, bonus, assureFullInsertion = false).completed
        if (granted == 0) return
        val remaining = charges - granted
        if (remaining == 0) {
            inventory[slot] = null
            player.message("Your blood essence has been destroyed after crafting 1,000 runes.")
        } else {
            inventory[slot] = Item(active).putAttr(CHARGES, remaining)
            val suffix = if (granted == 1) "" else "s"
            player.message("You manage to extract power from the Blood Essence and craft $granted extra rune$suffix.")
        }
    }

    /** The charges of the active blood essence in the backpack (RuneLite Item Charges), -1 when there is none. */
    fun activeCharges(player: Player): Int = player.inventory.items.firstOrNull { it?.id == ACTIVE }?.let(::charges) ?: -1

    private fun charges(item: Item): Int = (item.getAttr(CHARGES) ?: 0).coerceIn(0, MAX_CHARGES)
}
