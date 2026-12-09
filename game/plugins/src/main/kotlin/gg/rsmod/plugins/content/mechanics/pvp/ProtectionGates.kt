package gg.rsmod.plugins.content.mechanics.pvp

import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.ext.message

/**
 * DMM-OSRS-GELIJK 25 (09-12): OSRS Wiki Deadman Mode, Protection: "During the protection period, players cannot ... Enter the boss
 * lairs of Callisto, Venenatis, Vet'ion, Artio, Spindel, or Cal'varion; Enter the Revenant Caves; Enter the boss lairs of the God Wars
 * Dungeon generals" (breach monsters, chests and raids already have their own gate). Annihilation: "Certain bosses cannot be fought
 * while the protection period is in effect". The Wiki quotes no text for these doors: [REFUSAL] is our own short line (keuze agent).
 */
object ProtectionGates {
    const val REFUSAL = "You can't enter this area while you have PvP protection."

    /** True (and the refusal line) when [player] still has PvP protection; the caller then does not let him in. */
    fun refuse(player: Player): Boolean {
        if (!BeginnerProtection.isProtected(player)) return false
        player.message(REFUSAL)
        return true
    }
}
