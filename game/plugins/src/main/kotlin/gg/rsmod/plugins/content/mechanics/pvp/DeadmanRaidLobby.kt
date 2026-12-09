package gg.rsmod.plugins.content.mechanics.pvp

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.closeInterface
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.content.activity.cox.CoxRaids
import gg.rsmod.plugins.content.activity.toa.ToaMap
import gg.rsmod.plugins.content.mechanics.death.ItemRiskValueProvider

/** Lobby access from OSRS Wiki, Deadman: Annihilation § Raids. */
object DeadmanRaidLobby {
    const val MIN_RISK = 500_000L
    const val REFUSAL = "You must risk at least 500,000 in alchemy value and have no PvP protection to enter."

    // The existing Jaltevas Pyramid exit, in the hall just outside the lobby.
    val TOA_EXIT = Tile(3356, 2712)
    private val COX_FALLBACK = Tile(1295, 3494)

    fun canEnter(player: Player): Boolean =
        !BeginnerProtection.isProtected(player) && alchemyRisk(player) >= MIN_RISK

    private fun alchemyRisk(player: Player): Long {
        val definitions = player.world.definitions
        val value = ItemRiskValueProvider { id ->
            if (id == Items.COINS_995) 1L
            else (definitions.getNullable(ItemDef::class.java, id)?.cost ?: 0).coerceAtLeast(0).toLong() * 3 / 5
        }
        return RiskSkull.calculateRiskedValue(player, value)
    }

    /** Called for walking, arrivals via alternate teleports, and inventory changes after entry. */
    fun enforce(player: Player): Boolean {
        val tile = player.tile
        val toa = ToaMap.inLobby(tile)
        if (!toa && !CoxRaids.inLobby(tile)) return true
        if (canEnter(player)) return true

        val exit = if (toa) TOA_EXIT else coxExit(player)
        player.closeInterface(InterfaceDestination.MAIN_SCREEN)
        player.closeInterface(InterfaceDestination.TAB_AREA)
        player.message(REFUSAL)
        player.teleportTo(exit)
        return false
    }

    private fun coxExit(player: Player): Tile =
        CityGuards.nearestWalkable(player.world, player.tile, radius = 24) { tile ->
            !CoxRaids.inLobby(tile) && Direction.values().any { direction ->
                direction != Direction.NONE && !direction.isDiagonal() &&
                    player.world.collision.canTraverse(tile, direction, projectile = false, water = false)
            }
        } ?: COX_FALLBACK
}
