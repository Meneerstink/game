package gg.rsmod.plugins.content.items.store

import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.priv.Privilege
import gg.rsmod.plugins.api.ext.message

/**
 * STORE-INHOUD-2912: the two chests of the keys, placed by data/cfg/home_decor.txt at the south side of the Grand Exchange hall, right of the
 * entrance (owner 29-12: "geef de chest gaan op een vaste plek bij home"). The locs come from StoreKeyChestTool. Not for sale yet: without a key
 * they stay shut.
 */
object StoreChests {
    /** Chest -> the key that opens it. */
    val KEYS: Map<Int, Int> = mapOf(StoreItems.DEADMAN_CHEST to StoreItems.DEADMAN_KEY, StoreItems.FORTUNE_CHEST to StoreItems.DEADMANS_FORTUNE_KEY)

    const val SHUT = "The chest is locked and will not open yet."

    /** One key of the backpack in the lock. */
    fun open(
        player: Player,
        chest: Int,
    ): StoreBoxes.Result {
        val key = KEYS.getValue(chest)
        val slot = player.inventory.rawItems.indexOfFirst { it?.id == key }
        if (slot < 0) {
            player.message(if (sees(player)) "You need a ${StoreItems.ALL.getValue(key).first} to open this chest." else SHUT)
            return StoreBoxes.Result.NO_BOX
        }
        player.animate(OPEN_ANIMATION)
        return StoreBoxes.open(player, slot).also { report(player, it) }
    }

    fun rewards(
        player: Player,
        chest: Int,
    ) = if (sees(player)) StoreOdds.open(player, KEYS.getValue(chest)) else player.message(SHUT)

    /** Until the Store sells them only an admin, or who holds the key, reads what is inside. */
    private fun sees(player: Player): Boolean =
        player.world.privileges.isEligible(player.privilege, Privilege.ADMIN_POWER) || KEYS.values.any { player.inventory.contains(it) }

    /** What the player reads when nothing opened. */
    fun report(
        player: Player,
        result: StoreBoxes.Result,
    ) = when (result) {
        StoreBoxes.Result.NO_ROOM -> player.message("You need more room in your backpack or bank before you open this.")
        StoreBoxes.Result.SHUT -> player.message(StoreLamps.SHUT)
        else -> Unit
    }

    /** As every chest here (2009scape AnimationID.HUMAN_OPEN_CHEST). */
    private const val OPEN_ANIMATION = 536
}
