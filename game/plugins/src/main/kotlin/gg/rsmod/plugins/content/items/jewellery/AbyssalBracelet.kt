package gg.rsmod.plugins.content.items.jewellery

import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.message

/**
 * ABYSSAL-BRACELET-3112 (owner 31-12 "Ja, erbij"). OSRS Wiki "Abyssal bracelet": "Wearing the bracelet will prevent the player from being
 * skulled when entering the Abyss. Each bracelet holds 5 charges, and 1 charge is used each time the wearer enters the Abyss. When all
 * charges are used, the bracelet crumbles to dust. If already skulled when entering the Abyss while wearing the bracelet, the bracelet will
 * prevent the duration of the skull from resetting [...] This does not consume any charges." Made with Lvl-4 Enchant or an Enchant diamond
 * tablet on a diamond bracelet (EnchantmentData). The wiki does not give the chat lines: these follow the other bracelets of this server.
 */
object AbyssalBracelet {
    /** (1) to (5). */
    val ITEMS = listOf(Items.ABYSSAL_BRACELET_1, Items.ABYSSAL_BRACELET_2, Items.ABYSSAL_BRACELET_3, Items.ABYSSAL_BRACELET_4, Items.ABYSSAL_BRACELET_5)
    private val COUNT = listOf("one charge", "two charges", "three charges", "four charges", "five charges")

    fun charges(item: Int): Int = ITEMS.indexOf(item) + 1

    fun chargeMessage(charges: Int): String =
        if (charges > 0) "Your abyssal bracelet has ${COUNT[charges - 1]} left." else "Your abyssal bracelet crumbles to dust."

    fun worn(player: Player): Item? = player.equipment[EquipmentType.GLOVES.id]?.takeIf { it.id in ITEMS }

    /**
     * [player] arrives in the Abyss. True when a worn bracelet stops the skull (or, for a player who [skulled] already is, the restart of
     * its time, which is free); only a skull that would have been new costs a charge.
     */
    fun protects(
        player: Player,
        skulled: Boolean,
    ): Boolean {
        val bracelet = worn(player) ?: return false
        if (skulled) return true
        val left = charges(bracelet.id) - 1
        if (!JewelleryCharge.spend(player, bracelet.id, ITEMS.getOrElse(left - 1) { -1 }, EquipmentType.GLOVES)) return false
        player.message(chargeMessage(left))
        return true
    }
}
