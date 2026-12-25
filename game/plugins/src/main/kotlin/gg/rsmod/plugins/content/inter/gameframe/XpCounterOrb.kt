package gg.rsmod.plugins.content.inter.gameframe

import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.ext.setVarp

/**
 * RESET-TOTAL-XP-1812 (owner 18-12: "reset total xp doet niks"): the 2011 XP counter orb (548:0 fixed, 746:229 resizable) has two
 * ops in the cache, "Toggle XP Total" (op 1 = opcode 61, the client's own script) and "Reset XP Total" (op 8 = IF_BUTTON8, opcode
 * 10; read from the cache for SPELER-20261225-1, the earlier note said op 2). The client's box showed the total of all skills, so the
 * reset was not visible; since then the client (RspsXpDrops.resetCounter) shows this counter after a reset. It is varp 1801
 * (gained XP x10, Player.addXp); reset puts it back to 0, as the 667 donors' resetCounterXP (Darkan Skills.java:494) does.
 */
object XpCounterOrb {
    const val COUNTER_VARP = 1801
    const val FIXED_FRAME = 548
    const val FIXED_COMPONENT = 0
    const val RESIZABLE_FRAME = 746
    const val RESIZABLE_COMPONENT = 229
    const val RESET_OPCODE = 10

    /** True when [opcode] is "Reset XP Total"; the counter is then 0. */
    fun click(
        player: Player,
        opcode: Int,
    ): Boolean {
        if (opcode != RESET_OPCODE) return false
        player.setVarp(COUNTER_VARP, 0)
        return true
    }
}
