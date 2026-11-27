package gg.rsmod.plugins.content.skills.slayer

import gg.rsmod.game.model.combat.NpcEncounter
import gg.rsmod.game.model.entity.Npc

/** Wiki Slayer: XP is Hitpoints times the monster's XP bonus. Native lifepoints are ten per OSRS hitpoint. */
object SlayerXp {
    fun forKill(npc: Npc): Double {
        val configured = NpcEncounter.slayerXp(npc)
        if (configured > 0.0) return configured
        return npc.combatDef.lifepoints.coerceAtLeast(0) / 10.0 * npc.combatDef.xpMultiplier.coerceAtLeast(0.0)
    }
}
