package gg.rsmod.plugins.content.areas.kourend

import gg.rsmod.game.model.timer.TimerKey
import gg.rsmod.plugins.content.skills.mining.Mining
import gg.rsmod.plugins.content.skills.mining.RockType

/*
 * The sulphur mine in the north-west of Lovakengj (OSRS Wiki "Sulphur mine", "Volcanic sulphur (rock)", "Poison gas cloud", 25-12-2026):
 * volcanic sulphur at 42 Mining for 35 xp, only with a mask on, between drifting clouds of gas. The clouds hurt everybody in the 3x3
 * around their south-west tile, 1 to 3 every tick and 1 with a mask. The Blast Mine next to it is left out (owner 25-12).
 */
shortcutMine(SulphurMine.ROCK)

fun shortcutMine(rock: Int) {
    if (world.definitions.getNullable(gg.rsmod.game.fs.def.ObjectDef::class.java, rock) == null) return
    on_obj_option(obj = rock, option = "mine") {
        if (!SulphurMine.masked(player)) {
            player.message(SulphurMine.CHOKE)
            return@on_obj_option
        }
        val obj = player.getInteractingGameObj()
        player.queue { Mining.mineRock(this, obj, RockType.VOLCANIC_SULPHUR) }
    }
}

SulphurMine.CLOUDS.forEach { spawn_npc(npc = SulphurMine.CLOUD, x = it.x, z = it.z, height = 0, walkRadius = 12) }

val GAS = TimerKey()

on_enter_region(SulphurMine.REGION) { player.timers[GAS] = 1 }
on_login { if (player.tile.regionId == SulphurMine.REGION) player.timers[GAS] = 1 }
on_timer(GAS) {
    if (player.tile.regionId != SulphurMine.REGION) return@on_timer
    player.timers[GAS] = 1
    if (player.isDead() || !SulphurMine.near(player.tile)) return@on_timer
    var clouds = 0
    world.npcs.forEach { if (it.id == SulphurMine.CLOUD && SulphurMine.touches(it.tile, player.tile)) clouds++ }
    if (clouds > 0) player.hit(if (SulphurMine.masked(player)) 1 else 1 + world.random(2))
}
