package gg.rsmod.plugins.content.skills.hunter

// The implings of Gielinor: a new set every thirty minutes ([ImplingSpawns]).
on_world_init { ImplingSpawns.startCycle(world) }
on_timer(ImplingSpawns.CycleTimer) { ImplingSpawns.startCycle(world) }
on_timer(ImplingSpawns.AppearTimer) { ImplingSpawns.appear(world) }
