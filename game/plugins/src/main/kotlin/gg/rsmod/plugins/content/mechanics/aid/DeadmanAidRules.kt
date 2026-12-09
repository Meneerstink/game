package gg.rsmod.plugins.content.mechanics.aid

import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.ext.isMulti
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.content.mechanics.pvp.BankSecurity

/**
 * DMM-OSRS-GELIJK 19: the permanent Deadman world restrictions on helping another player (OSRS Wiki "Deadman Mode", Other disabled
 * content and restrictions):
 * - "Teleother and Tele Group spells cannot be cast in single-way combat areas" (update 2017: the same restriction as single-way
 *   areas in the Wilderness). Both the caster and the player being teleported must stand in a multicombat area.
 * - "Energy Transfer cannot be cast on players who have recently been in combat" (Mod Ash 03-08-2021: a custom check on when they
 *   were last in combat, with a message that says "on this world").
 *
 * The Wiki quotes none of the refusal texts: [SINGLE_WAY], [TARGET_SINGLE_WAY] and [ENERGY_TRANSFER_COMBAT] are our own short
 * OSRS-style lines (keuze agent, like the guarded-area refusal of punt 17). "Recently in combat" = an attack on either side within
 * [RECENT_COMBAT_TICKS], the 20 ticks OSRS PvP worlds use for the trade lock after combat (OSRS Wiki "PvP world"), read from the
 * same mark `Combat.postAttack` sets for the Deadman deposit rule ([BankSecurity.LAST_COMBAT_CYCLE_ATTR]).
 */
object DeadmanAidRules {
    const val SINGLE_WAY = "You can't cast this spell in a single-way combat area."
    const val TARGET_SINGLE_WAY = "That player is in a single-way combat area."
    const val ENERGY_TRANSFER_COMBAT = "You can't cast this spell on a player who has recently been in combat on this world."

    const val RECENT_COMBAT_TICKS = 20

    fun inMulti(player: Player): Boolean = player.tile.isMulti(player.world)

    /** Teleother: refuses (and tells [caster]) unless both stand in a multicombat area. */
    fun teleotherAllowed(
        caster: Player,
        target: Player,
    ): Boolean {
        if (!inMulti(caster)) {
            caster.message(SINGLE_WAY)
            return false
        }
        if (!inMulti(target)) {
            caster.message(TARGET_SINGLE_WAY)
            return false
        }
        return true
    }

    /** Tele Group: the caster must stand in a multicombat area (checked before runes are used). */
    fun teleGroupAllowed(caster: Player): Boolean {
        if (inMulti(caster)) return true
        caster.message(SINGLE_WAY)
        return false
    }

    fun recentlyInCombat(
        player: Player,
        now: Int = player.world.currentCycle,
    ): Boolean {
        val last = player.attr[BankSecurity.LAST_COMBAT_CYCLE_ATTR] ?: return false
        return now - last in 0 until RECENT_COMBAT_TICKS
    }

    /** Energy Transfer: refused when [target] was in combat within [RECENT_COMBAT_TICKS]. */
    fun energyTransferAllowed(
        caster: Player,
        target: Player,
    ): Boolean {
        if (!recentlyInCombat(target)) return true
        caster.message(ENERGY_TRANSFER_COMBAT)
        return false
    }
}
