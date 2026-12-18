package gg.rsmod.plugins.content.npcs.definitions.undeads

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.COMBAT_TARGET_FOCUS_ATTR
import gg.rsmod.game.model.timer.ACTIVE_COMBAT_TIMER
import gg.rsmod.plugins.content.npcs.definitions.undeads.MortonShadows.Step

/**
 * NPC-ZONDER-ANIMATIE-1312: a Mort'ton Shadow fights as its Shade (Darkan Shade.java:83-89, see [MortonShadows]).
 * Checked every tick like Darkan's processNPC.
 */

val SHADOW_TICK = TimerKey()
val LAST_COMBAT_TICK = AttributeKey<Int>()

MortonShadows.SHADE_OF.keys.forEach { shadow ->
    on_npc_spawn(npc = shadow) {
        npc.setTransmogId(-1)
        npc.attr.remove(LAST_COMBAT_TICK)
        npc.timers[SHADOW_TICK] = 1
    }
}

on_timer(SHADOW_TICK) {
    val shade = MortonShadows.SHADE_OF[npc.id] ?: return@on_timer
    npc.timers[SHADOW_TICK] = 1
    if (!npc.isAlive()) return@on_timer
    val now = world.currentCycle
    val attacking = npc.attr[COMBAT_TARGET_FOCUS_ATTR]?.get()?.isAlive() == true
    if (attacking || npc.timers.has(ACTIVE_COMBAT_TIMER)) npc.attr[LAST_COMBAT_TICK] = now
    when (MortonShadows.step(npc.getTransmogId() == shade, npc.attr[LAST_COMBAT_TICK] ?: -1, now)) {
        Step.BECOME_SHADE -> {
            npc.setTransmogId(shade)
            npc.animate(MortonShadows.ANIM_RISE)
        }
        Step.BECOME_SHADOW -> {
            npc.setTransmogId(-1)
            npc.setCurrentLifepoints(npc.getMaximumLifepoints())
        }
        Step.NONE -> Unit
    }
}
