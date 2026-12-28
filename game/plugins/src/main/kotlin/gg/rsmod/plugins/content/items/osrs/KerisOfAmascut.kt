package gg.rsmod.plugins.content.items.osrs

import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.ext.getEquipment

/**
 * OSRS Wiki "Keris partisan of amascut": +108 stab and +67 Strength inside the Tombs of Amascut, +58 and +45 (as the other partisans)
 * everywhere else. items.yml holds the inside values.
 */
object KerisOfAmascut {
    const val ITEM = 24653
    const val OUTSIDE_PENALTY = 67 - 45
    const val OUTSIDE_STAB_PENALTY = 108 - 58

    /** What the Strength bonus loses where [player] stands. */
    fun outsideToa(player: Player): Int = if (isOutside(player)) OUTSIDE_PENALTY else 0

    /** What the stab attack bonus loses where [player] stands. */
    fun outsideToaStab(player: Player): Int = if (isOutside(player)) OUTSIDE_STAB_PENALTY else 0

    private fun isOutside(player: Player): Boolean {
        if (player.getEquipment(EquipmentType.WEAPON)?.id != ITEM) return false
        val inside = gg.rsmod.plugins.content.activity.toa.ToaLobby.of(player.world).raid(player.uid)?.contains(player) == true
        return !inside
    }
}
