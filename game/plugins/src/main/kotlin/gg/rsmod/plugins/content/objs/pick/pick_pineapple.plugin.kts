package gg.rsmod.plugins.content.objs.pick

/*
 * Night run 26-12: the wild pineapple plants did nothing. OSRS Wiki "Pineapple Plant (wild)": near Brimhaven a plant holds five pineapples
 * (1408 full ... 1412 one, 1413 picked), on Ape Atoll one (4827, then 1413); picking takes one tick; once picked it regrows in 5 minutes.
 */
val PICKED = 1413
val REGROW = 500

fun next(plant: Int): Int = if (plant == 4827) PICKED else plant + 1

listOf(1408, 1409, 1410, 1411, 1412, 4827).forEach { plant ->
    on_obj_option(obj = plant, option = "Pick") {
        val obj = player.getInteractingGameObj()
        if (!obj.isSpawned(world)) return@on_obj_option
        if (!player.inventory.add(Items.PINEAPPLE).hasSucceeded()) {
            player.message("You don't have enough inventory space.")
            return@on_obj_option
        }
        player.animate(Anims.REACH_DOWN)
        player.playSound(Sfx.PICK2)
        val left = DynamicObject(id = next(plant), type = obj.type, rot = obj.rot, tile = Tile(obj.tile))
        world.spawn(left)
        if (left.id == PICKED) {
            world.queue {
                wait(REGROW)
                world.spawn(DynamicObject(id = if (plant == 4827) 4827 else 1408, type = obj.type, rot = obj.rot, tile = Tile(obj.tile)))
            }
        }
    }
}

on_obj_option(obj = PICKED, option = "Pick") { player.message("There are no pineapples left on this plant.") }
