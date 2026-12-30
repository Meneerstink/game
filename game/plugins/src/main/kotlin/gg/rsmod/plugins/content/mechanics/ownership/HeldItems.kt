package gg.rsmod.plugins.content.mechanics.ownership

import gg.rsmod.game.model.container.ContainerStackType
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.ContainerKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.ext.giveOrDrop
import gg.rsmod.plugins.api.ext.message

/**
 * OPEN-VENSTER-KWIJT-3012 (test plan 30-12, part 230): items on an open screen that takes them out of the inventory - the Price checker,
 * the party room chest and a duel stake. They used to live in memory only, so the autosave wrote an inventory without them and a server
 * that stopped before the screen closed lost them. Each one is a real container of the player now: saved with everything else, in the
 * same write as the inventory, and given back at the next login.
 */
object HeldItems {
    val PRICE_CHECKER = ContainerKey("held_price_checker", capacity = 28, stackType = ContainerStackType.NORMAL)
    val PARTY_ROOM = ContainerKey("held_party_room", capacity = 8, stackType = ContainerStackType.NORMAL)
    val DUEL_STAKE = ContainerKey("held_duel_stake", capacity = 28, stackType = ContainerStackType.NORMAL)
    val KEYS = listOf(PRICE_CHECKER, PARTY_ROOM, DUEL_STAKE)

    /** The container of a screen that opens now; whatever a crash left in it is given back first. */
    fun open(player: Player, key: ContainerKey): ItemContainer {
        giveBack(player, key)
        return player.containers.getOrPut(key) { ItemContainer(player.world.definitions, key) }
    }

    /** Login: no screen is open, so everything still held was left there by a server that stopped. */
    fun recover(player: Player) {
        if (KEYS.count { giveBack(player, it) } > 0) player.message("The items you had on an open screen have been given back.")
    }

    private fun giveBack(player: Player, key: ContainerKey): Boolean {
        val held = player.containers[key]?.takeIf { !it.isEmpty } ?: return false
        val items = held.rawItems.filterNotNull()
        held.removeAll()
        items.forEach { giveOrDrop(player, it) }
        return true
    }
}
