package gg.rsmod.plugins.content.skills.slayer

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player

/**
 * Owner 1-1-2027 "kraken ka ik niet waken": some bosses may only be fought on a Slayer task. Staff that goes to a monster with the Item Tool
 * may fight without one, until he logs out; his own task stays as it is.
 */
object SlayerFreePass {
    private val PASS = AttributeKey<Boolean>()

    fun give(player: Player) {
        player.attr[PASS] = true
    }

    fun has(player: Player): Boolean = player.attr[PASS] == true
}
