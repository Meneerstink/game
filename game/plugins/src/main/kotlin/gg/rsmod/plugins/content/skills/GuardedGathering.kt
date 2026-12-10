package gg.rsmod.plugins.content.skills

import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.entity.zoneTile
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.content.mechanics.pvp.CityGuards

/** Permanent Deadman restricts flax and natural yew and magic trees in guarded areas. */
object GuardedGathering {
    const val REFUSAL = "You can't do that whilst in a guarded area, it's guarded!"

    fun blocked(player: Player): Boolean {
        if (!CityGuards.isGuardedZone(player.zoneTile())) return false
        player.message(REFUSAL)
        return true
    }
}
