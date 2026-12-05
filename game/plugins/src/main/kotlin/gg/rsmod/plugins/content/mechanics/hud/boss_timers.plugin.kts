package gg.rsmod.plugins.content.mechanics.hud

/** RUNELITE-PLUGINS-12/07: RuneLite Boss Timers - the respawn timer of a boss that starts waiting its respawn (BossTimers). */
on_world_init {
    world.plugins.bindNpcRespawnWait { npc, ticks ->
        try {
            BossTimers.onRespawnWait(npc, ticks)
        } catch (e: Exception) {
            gg.rsmod.game.model.Trace.crash("boss timer for npc ${npc.id}", e)
        }
    }
}
