package gg.rsmod.plugins.content.areas.poh

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player

/**
 * HUIS-LEEG-3112 (owner 31-12: "ook me huis helemaal leeg maken de spirit tree eruit de pool eruit"): once, on the owner's own account
 * [OWNER], everything built in the house goes: every built room with its furniture, the dining table and the garden theme. What is left is
 * what a new house is: the garden with the exit portal. Nobody else's house is touched.
 *
 * Nothing is lost: the old rooms and furniture stay saved under [BACKUP_ROOMS_ATTR] / [BACKUP_FURNITURE_ATTR], items stored in the costume
 * room move to the bank ([PohStorage.returnToBank], which runs right after this on login) and pets in the pet house stay stored.
 */
object PohClear3112 {
    const val OWNER = "anudd"

    private val DONE_ATTR = AttributeKey<Boolean>(persistenceKey = "poh_cleared_3112")
    val BACKUP_ROOMS_ATTR = AttributeKey<MutableList<String>>(persistenceKey = "poh_rooms_before_3112")
    val BACKUP_FURNITURE_ATTR = AttributeKey<MutableList<String>>(persistenceKey = "poh_furniture_before_3112")

    /** True when the house was emptied now. */
    fun onLogin(player: Player): Boolean {
        if (!player.username.equals(OWNER, ignoreCase = true) || player.attr[DONE_ATTR] == true) return false
        player.attr[PohRooms.ROOMS_ATTR]?.takeIf { it.isNotEmpty() }?.let { player.attr[BACKUP_ROOMS_ATTR] = it.toMutableList() }
        player.attr[PohRooms.FURNITURE_ATTR]?.takeIf { it.isNotEmpty() }?.let { player.attr[BACKUP_FURNITURE_ATTR] = it.toMutableList() }
        player.attr.remove(PohRooms.ROOMS_ATTR)
        player.attr.remove(PohRooms.FURNITURE_ATTR)
        player.attr.remove(PlayerHouse.DINING_TABLE_ATTR)
        player.attr[PlayerHouse.GARDEN_THEME_ATTR] = false
        player.attr[DONE_ATTR] = true
        return true
    }
}
