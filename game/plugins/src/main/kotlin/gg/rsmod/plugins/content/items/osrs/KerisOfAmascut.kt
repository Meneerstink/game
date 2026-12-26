package gg.rsmod.plugins.content.items.osrs

import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.ext.getEquipment

/** OSRS Wiki "Keris partisan of amascut": +67 Strength inside the Tombs of Amascut, +45 (as the other partisans) everywhere else. */
object KerisOfAmascut {
    const val ITEM = 24653
    const val OUTSIDE_PENALTY = 67 - 45

    fun outsideToa(player: Player): Int {
        if (player.getEquipment(EquipmentType.WEAPON)?.id != ITEM) return 0
        val inside = gg.rsmod.plugins.content.activity.toa.ToaLobby.of(player.world).raid(player.uid)?.contains(player) == true
        return if (inside) 0 else OUTSIDE_PENALTY
    }
}
