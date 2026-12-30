package gg.rsmod.plugins.content.npcs.definitions.humanoids

import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.content.combat.isAttacking

/**
 * OSRS Wiki "Al Kharid warrior": "When the player draws the aggression of an Al Kharid warrior, nearby warriors will say 'Brother, I will
 * help thee with this infidel!' and attempt to attack you." (audit 30-12, a TODO since the start.) Outside multi-combat the attempt is
 * refused like any other second attacker.
 */
object AlKharidWarriors {
    const val SHOUT = "Brother, I will help thee with this infidel!"
    const val RANGE = 5

    /** [attacked] just turned on [player]. */
    fun help(
        attacked: Npc,
        player: Player,
    ) {
        if (attacked.id != Npcs.ALKHARID_WARRIOR) return
        brothers(attacked).forEach { brother ->
            if (!brother.hasLineOfSightTo(player, true, 2 * RANGE)) return@forEach
            brother.forceChat(SHOUT)
            brother.attack(player, notifyRefusal = false)
        }
    }

    /** The idle warriors around [attacked]. */
    fun brothers(attacked: Npc): List<Npc> {
        val out = ArrayList<Npc>()
        attacked.world.npcs.forEach { npc ->
            if (npc !== attacked && npc.id == Npcs.ALKHARID_WARRIOR && !npc.isDead() && !npc.isAttacking() && npc.tile.isWithinRadius(attacked.tile, RANGE)) out += npc
        }
        return out
    }
}
