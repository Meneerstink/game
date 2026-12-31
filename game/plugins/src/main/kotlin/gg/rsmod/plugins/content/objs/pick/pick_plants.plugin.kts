package gg.rsmod.plugins.content.objs.pick

import gg.rsmod.game.model.entity.DynamicObject

// Night run 26-12: these plants had "Pick" and nothing behind it. Items and the 30 ticks: 2009scape FieldPickingPlugin.java.
val PLANTS =
    mapOf(
        29113 to Items.FEVER_GRASS, // Oo'glog
        29114 to Items.LAVENDER,
        29115 to Items.TANSYMUM,
        29116 to Items.PRIMWEED,
        29117 to Items.STINKBLOOM,
        6311 to Items.BLACK_MUSHROOM, // Uzer ruins and the goblin cave (31-12)
        5006 to Items.TROLLWEISS,
        12615 to Items.TCHIKI_MONKEY_NUTS,
        15846 to Items.RED_FLOWERS_8938,
        15872 to Items.BLUE_FLOWERS_8936,
    )
val PLANT_RESPAWN = 30

PLANTS.forEach { (plant, item) ->
    on_obj_option(obj = plant, option = "pick") {
        val obj = player.getInteractingGameObj()
        player.queue {
            if (!world.isSpawned(obj)) return@queue
            if (player.inventory.isFull) {
                player.message("You don't have enough space in your inventory.")
                return@queue
            }
            player.animate(Anims.REACH_DOWN)
            wait(1)
            if (!world.isSpawned(obj) || !player.inventory.add(item).hasSucceeded()) return@queue
            player.playSound(Sfx.PICK2)
            world.remove(obj)
            world.queue {
                wait(PLANT_RESPAWN)
                world.spawn(DynamicObject(obj))
            }
        }
    }
}
