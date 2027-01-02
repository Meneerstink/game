package gg.rsmod.plugins.content.skills.agility

import gg.rsmod.plugins.api.ext.takeCoins
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Items

object BrimhavenArenaAccess {
    /** The owner left the arena out (23-12-2026): none of its obstacles or ticket dispensers work, so nobody pays 200 coins to get in. */
    const val OPEN = false

    val entrance = Tile(2809, 3194, 0)
    val exit = Tile(2805, 9590, 3)
    private val paid = AttributeKey<Boolean>(persistenceKey = "brimhaven_arena_entry_paid")

    // The OSRS fee buys one entry. 2009scape supplies the original 667 ladder landings.
    fun pay(player: Player): String {
        if (hasPaid(player)) return "Avast there, ye've already paid!"
        if (!player.takeCoins(200, assureFullRemoval = true).hasSucceeded()) {
            return "You don't have the 200 coin entrance fee."
        }
        player.attr[paid] = true
        return "You give Cap'n Izzy the 200 coin entrance fee."
    }

    fun hasPaid(player: Player): Boolean = player.attr[paid] == true

    fun enter(player: Player): Boolean {
        if (!hasPaid(player)) return false
        val landing = exit.transform(0, -1)
        player.moveTo(landing)
        if (player.tile != landing) return false
        player.attr.remove(paid)
        return true
    }
}
