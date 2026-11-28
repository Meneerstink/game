package gg.rsmod.plugins.content.skills.slayer

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.SLAYER_AMOUNT
import gg.rsmod.game.model.attr.SLAYER_ASSIGNMENT
import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.content.areas.tzhaar.fightcaves.FightCaves

/** Wiki Slayer task/TzHaar: all waves give XP/helmet bonus; only Jad completes the one-kill task. */
object SlayerJad {
    val ACTIVE = AttributeKey<Boolean>(persistenceKey = "slayer_jad_task")
    private val waveNpcs = (2734..2746).toSet()
    fun active(player: Player): Boolean = player.attr[ACTIVE] == true &&
        player.attr[SLAYER_ASSIGNMENT] == SlayerAssignment.TZHAAR.identifier && (player.attr[SLAYER_AMOUNT] ?: 0) > 0
    fun matches(player: Player, npc: Npc): Boolean = active(player) && npc.id in waveNpcs && FightCaves.sessionFor(npc)?.player === player
    fun final(npc: Npc): Boolean = npc.id == Npcs.TZTOKJAD
    fun experience(npc: Npc): Double = if (final(npc)) 25250.0 else SlayerXp.forKill(npc)
    fun failed(player: Player) {
        if (!active(player)) return
        player.removeSlayerAssignment()
        player.attr.remove(ACTIVE)
    }
}
