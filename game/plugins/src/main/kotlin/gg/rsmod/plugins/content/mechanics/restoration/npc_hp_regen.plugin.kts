package gg.rsmod.plugins.content.mechanics.restoration

/** NPC-HP-REGEN: every [NpcHpRegen.INTERVAL] ticks each living npc below its maximum recovers 1 hitpoint (rules in [NpcHpRegen]). */
world.timers[NpcHpRegen.TIMER] = NpcHpRegen.INTERVAL
on_timer(NpcHpRegen.TIMER) {
    world.npcs.forEach { npc ->
        if (!npc.isSpawned()) return@forEach
        val current = npc.getCurrentLifepoints()
        val next = NpcHpRegen.next(current, npc.getMaximumLifepoints())
        if (next != current) npc.setCurrentLifepoints(next)
    }
    world.timers[NpcHpRegen.TIMER] = NpcHpRegen.INTERVAL
}
