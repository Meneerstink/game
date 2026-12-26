package gg.rsmod.plugins.content.areas.poh

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.mechanics.pvp.PvpSkull

/**
 * SPELER-20261225-18 (owner: "je kunt oneindig spawnnen op de ornate pools in poh kijk hoe osrs t doet"). OSRS Wiki "Ornate
 * rejuvenation pool": "The player must move at least one tile before interacting with the pool" and "This cannot be done if the player
 * was recently in PvP combat" ("You can't drink from the pool during combat.").
 */
object PoolDrink {
    private val DRANK_CYCLE = AttributeKey<Int>()

    const val IN_COMBAT = "You can't drink from the pool during combat."

    /** ADAPTED: how long a PvP hit counts as recent (10 seconds, the in-combat time of a player; the Wiki gives no number). */
    const val PVP_CYCLES = 17

    /** Null = he may drink; an empty text = nothing happens (the OSRS pool answers nothing until he has taken a step). */
    fun refusal(player: Player): String? = refusal(player.attr[DRANK_CYCLE], player.lastStepCycle, PvpSkull.cyclesSincePvpHit(player))

    internal fun refusal(
        drankCycle: Int?,
        lastStepCycle: Int,
        sincePvpHit: Int?,
    ): String? =
        when {
            sincePvpHit != null && sincePvpHit <= PVP_CYCLES -> IN_COMBAT
            drankCycle != null && lastStepCycle <= drankCycle -> ""
            else -> null
        }

    fun drank(player: Player) {
        player.attr[DRANK_CYCLE] = player.world.currentCycle
    }
}
