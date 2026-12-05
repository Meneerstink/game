package gg.rsmod.plugins.content.areas.godwars

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Npcs

/**
 * BOSSES-BARROWS-GWD punt 30: OSRS Wiki Commander_Zilyana/Strategies - "if Zilyana cannot attack her current target, she will change
 * her aggression to a nearby attacker". Measured 02-12 (probes/gwd_zilyana_kite.py): target A ran circles (1 hit in 90 s) while B
 * shot her from close by - she chased A 40 of 40 times.
 * ADAPTED (the Wiki gives no time): after [STALL_TICKS] game ticks without a swing she turns to the player who hit her most recently
 * (her damage map, last [ATTACKER_WINDOW] ticks) within [RADIUS] tiles; with nobody else she keeps her target.
 */
object ZilyanaRetarget {
    const val STALL_TICKS = 8
    const val ATTACKER_WINDOW = 25
    const val RADIUS = 10
    val IDS = setOf(Npcs.COMMANDER_ZILYANA, Npcs.COMMANDER_ZILYANA_14340)

    private val LAST_SWING = AttributeKey<Int>()

    fun swung(pawn: Pawn) {
        if (pawn is Npc && pawn.id in IDS) pawn.attr[LAST_SWING] = pawn.world.currentCycle
    }

    /** Pure rule: has she gone [STALL_TICKS] without a swing since [since] (a fresh fight counts from its first cycle)? */
    fun stalled(
        now: Int,
        since: Int,
    ): Boolean = now - since >= STALL_TICKS

    /** Called each combat cycle of an npc; returns the new target when she switched. */
    fun check(
        npc: Npc,
        target: Pawn,
    ): Player? {
        if (npc.id !in IDS) return null
        val now = npc.world.currentCycle
        val since = npc.attr[LAST_SWING] ?: now.also { npc.attr[LAST_SWING] = it }
        if (!stalled(now, since)) return null
        var next: Player? = null
        var best = Int.MIN_VALUE
        npc.world.players.forEach { p ->
            if (p === target || p.isDead() || p.tile.height != npc.tile.height || p.tile.getDistance(npc.tile) > RADIUS) return@forEach
            val hit = npc.damageMap[p]?.lastHitCycle ?: return@forEach
            if (now - hit < ATTACKER_WINDOW && hit > best) {
                best = hit
                next = p
            }
        }
        val chosen = next ?: return null
        npc.attr[LAST_SWING] = now
        return chosen
    }
}
