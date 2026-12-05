package gg.rsmod.plugins.content.mechanics.restoration

import gg.rsmod.game.model.timer.TimerKey

/**
 * NPC-HP-REGEN (nachtrun 05-12): npcs never recovered hitpoints. OSRS Wiki "Monster": "All monsters will recover hitpoints fairly slowly".
 * The rate is the donor's (Darkan Entity.processEntity: `if (tickCounter % 10 == 0) restoreHitPoints()` = +1 lifepoint of the x10 unit
 * every 10 ticks = 1 hitpoint per [INTERVAL] ticks on this server's 1:1 scale), the same as an unboosted player. Npcs with their own
 * faster recovery (Corporeal Beast, Kephri's minions) keep it on top. An npc above its maximum is left alone (boosted bosses).
 */
object NpcHpRegen {
    const val INTERVAL = 100
    val TIMER = TimerKey()

    /** The new hitpoints of an npc with [current] of [max]: one more, never above the maximum; dead or full = unchanged. */
    fun next(
        current: Int,
        max: Int,
    ): Int = if (current <= 0 || current >= max) current else current + 1
}
