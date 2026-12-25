package gg.rsmod.plugins.content.skills.slayer

// AUDIT-SLAYER-AFMAKEN (25-12): the terror dogs of Tarn's Lair. Nine dogs, level 100 and 110, on the spots of 2009scape npc_spawns.json
// (room 3138..3160,4643..4660; the same nine as the OSRS Wiki map). OSRS Wiki: multi-combat, no cannon, and the room drains Prayer
// "at a rate of 1 point per two game ticks".
listOf(3146 to 4649, 3148 to 4646, 3152 to 4648).forEach { (x, z) ->
    spawn_npc(npc = Npcs.TERROR_DOG, x = x, z = z, walkRadius = 3, direction = Direction.SOUTH)
}
listOf(3140 to 4653, 3140 to 4647, 3158 to 4647, 3158 to 4653, 3147 to 4657, 3150 to 4654).forEach { (x, z) ->
    spawn_npc(npc = Npcs.TERROR_DOG_5418, x = x, z = z, walkRadius = 3, direction = Direction.SOUTH)
}

val TERROR_DOG_REGION = 12616
val PRAYER_DRAIN = TimerKey()

fun inTerrorDogRoom(tile: Tile): Boolean = tile.x in 3136..3162 && tile.z in 4642..4662

on_enter_region(TERROR_DOG_REGION) { player.timers[PRAYER_DRAIN] = 2 }

on_timer(PRAYER_DRAIN) {
    if (player.tile.regionId != TERROR_DOG_REGION) return@on_timer
    if (inTerrorDogRoom(player.tile) && !player.isDead() && player.getCurrentPrayerPoints() > 0) player.alterPrayerPoints(-1)
    player.timers[PRAYER_DRAIN] = 2
}
