package gg.rsmod.plugins.content.mechanics.restoration

/**
 * NPC-HP-REGEN + HERC-NPC-REGEN-OPENRUNE: every tick each living npc runs its own regen clock (donor OpenRune NpcRegenProcessor);
 * when it fires, hitpoints and the drained/boosted combat stats step one level back toward the base (rules in [NpcHpRegen]).
 */
world.timers[NpcHpRegen.TIMER] = NpcHpRegen.INTERVAL
on_timer(NpcHpRegen.TIMER) {
    world.npcs.forEach { npc ->
        if (!npc.isSpawned()) return@forEach
        val current = npc.getCurrentLifepoints()
        if (current <= 0) return@forEach
        val (clock, step) = NpcHpRegen.tick(npc.regenClock, NpcHpRegen.rate(npc.id))
        npc.regenClock = clock
        if (!step) return@forEach
        val next = NpcHpRegen.next(current, npc.getMaximumLifepoints())
        if (next != current) npc.setCurrentLifepoints(next)
        val stats = npc.stats
        for (skill in 0 until stats.nStats) {
            val level = stats.getCurrentLevel(skill)
            val stepped = NpcHpRegen.stepToward(level, stats.getMaxLevel(skill))
            if (stepped != level) stats.setCurrentLevel(skill, stepped)
        }
    }
    world.timers[NpcHpRegen.TIMER] = NpcHpRegen.INTERVAL
}
