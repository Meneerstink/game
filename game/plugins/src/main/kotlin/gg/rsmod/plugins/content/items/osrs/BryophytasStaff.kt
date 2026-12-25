package gg.rsmod.plugins.content.items.osrs

import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.item.ItemAttribute
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.filterableMessage
import gg.rsmod.plugins.api.ext.getEquipment
import gg.rsmod.plugins.api.ext.message

/**
 * Bryophyta's staff (OSRS Wiki, read 25-12): holds up to 1,000 nature runes. Worn and charged "it acts as if the player is holding the
 * charged number of nature runes"; each spell that takes nature runes has a 1/15 chance to save one of them. Uncharging does not give the
 * runes back. Without charges it is the uncharged staff.
 */
object BryophytasStaff {
    const val UNCHARGED = 26288 // OSRS 22368
    const val CHARGED = 26292 // 22370
    const val ESSENCE = 26286 // 22372
    const val MAX_CHARGES = 1_000
    const val SAVE_CHANCE = 1.0 / 15
    const val ZAFF_PRICE = 50_000

    fun charges(item: Item?): Int = if (item?.id == CHARGED) item.attr[ItemAttribute.CHARGES] ?: 0 else 0

    fun withCharges(item: Item, charges: Int): Item =
        Item(if (charges > 0) CHARGED else UNCHARGED, item.amount).copyAttr(item).also {
            if (charges > 0) it.attr[ItemAttribute.CHARGES] = charges else it.attr.remove(ItemAttribute.CHARGES)
        }

    /** The nature runes a worn staff adds to those of the player; 0 for every other [rune]. */
    fun available(player: Player, rune: Int): Int = if (rune == Items.NATURE_RUNE) charges(player.getEquipment(EquipmentType.WEAPON)) else 0

    /** Takes up to [amount] nature runes out of the worn staff ([roll] 0.0 until 1.0 decides the saved one); returns what it paid for. */
    fun take(player: Player, rune: Int, amount: Int, roll: Double = player.world.randomDouble()): Int {
        val staff = player.getEquipment(EquipmentType.WEAPON)
        val paid = minOf(amount, available(player, rune))
        if (staff == null || paid <= 0) return 0
        val saved = if (roll < SAVE_CHANCE) 1 else 0
        if (saved == 1) player.filterableMessage("Your staff saved you a nature rune.")
        val left = charges(staff) - (paid - saved)
        player.equipment[EquipmentType.WEAPON.id] = withCharges(staff, left)
        if (left == 0) player.message("Your staff has run out of nature runes.")
        return paid
    }

    fun charge(player: Player, slot: Int) {
        val staff = player.inventory[slot] ?: return
        if (staff.id != UNCHARGED && staff.id != CHARGED) return
        val n = minOf(player.inventory.getItemCount(Items.NATURE_RUNE), MAX_CHARGES - charges(staff))
        if (n <= 0) return player.message("The staff is already fully charged.")
        if (!player.inventory.remove(Items.NATURE_RUNE, n, assureFullRemoval = true).hasSucceeded()) return
        player.inventory[slot] = withCharges(staff, charges(staff) + n)
        check(player, player.inventory[slot])
    }

    fun check(player: Player, item: Item?) {
        val n = charges(item)
        player.message(if (n == 0) "Your staff has no charges." else "Your staff has $n charge${if (n == 1) "" else "s"}.")
    }

    fun uncharge(player: Player, slot: Int) {
        val staff = player.inventory[slot] ?: return
        if (staff.id == CHARGED) player.inventory[slot] = withCharges(staff, 0)
    }
}
