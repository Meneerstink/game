package gg.rsmod.plugins.content.npcs

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.plugins.api.cfg.Npcs

object ZombieSwabs {
    private val intimidated = AttributeKey<Int>("intimidated_zombie_swabs")
    private val ids = Npcs.ZOMBIE_SWAB..Npcs.ZOMBIE_SWAB_2848

    fun intimidate(attributes: AttributeMap, npcId: Int): Boolean {
        require(npcId in ids)
        val flag = 1 shl (npcId - ids.first)
        val previous = attributes.getOrDefault(intimidated, 0)
        if ((previous and flag) != 0) return false
        attributes[intimidated] = previous or flag
        return true
    }

    fun leavesAlone(attributes: AttributeMap, npcId: Int): Boolean {
        if (npcId !in ids) return false
        val flag = 1 shl (npcId - ids.first)
        return (attributes.getOrDefault(intimidated, 0) and flag) != 0
    }
}
