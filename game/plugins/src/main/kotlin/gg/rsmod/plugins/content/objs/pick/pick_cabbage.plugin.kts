package gg.rsmod.plugins.content.objs.pick

val RESPAWN_DELAY = 100

// Night run 26-12: the cabbages of Harmony Island (22301) and Draynor Manor (11494) did nothing. OSRS Wiki "Cabbage (scenery)" and
// "Cabbage (Draynor Manor)": the manor's seven plants give their own cabbage (1967, +Defence when eaten) and no seeds.
listOf(Objs.CABBAGE_1161, 22301, 11494).forEach { cabbage -> on_obj_option(obj = cabbage, option = "pick", lineOfSightDistance = 0) {
    val obj = player.getInteractingGameObj()

    if (obj.isSpawned(world)) {
        player.queue {
            val route = player.walkTo(this, obj.tile)
            if (route.success) {
                if (player.inventory.isFull) {
                    player.message("You don't have room for this cabbage.")
                    return@queue
                }
                player.animate(Anims.REACH_DOWN)
                val item = if (cabbage == 11494) Items.CABBAGE_1967 else if (world.percentChance(5.0)) Items.CABBAGE_SEED else Items.CABBAGE
                wait(
                    player.world.definitions
                        .get(AnimDef::class.java, Anims.REACH_DOWN)
                        .cycleLength,
                )
                // Two players picking the same plant: only the first gets it.
                if (!obj.isSpawned(world) || !player.inventory.add(item = item).hasSucceeded()) return@queue
                player.playSound(Sfx.PICK2)
                world.remove(obj)
                world.queue {
                    wait(RESPAWN_DELAY)
                    world.spawn(DynamicObject(obj))
                }
            } else {
                player.message(Entity.YOU_CANT_REACH_THAT)
            }
        }
    }
} }
