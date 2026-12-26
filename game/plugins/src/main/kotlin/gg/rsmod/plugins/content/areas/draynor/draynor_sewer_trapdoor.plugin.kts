package gg.rsmod.plugins.content.areas.draynor

on_obj_option(Objs.TRAPDOOR_6434, "Open") {
    val interacting = player.getInteractingGameObj()
    player.lockingQueue(lockState = LockState.FULL) {
        player.animate(Anims.REACH_FORWARD)
        wait(2)
        world.spawn(DynamicObject(Objs.TRAPDOOR_6435, interacting.type, interacting.rot, interacting.tile))
    }
    world.queue {
        // Trapdoor to sewer closes automatically, wait 1 minute and then close it back
        wait(100)
        world.spawn(DynamicObject(Objs.TRAPDOOR_6434, interacting.type, interacting.rot, interacting.tile))
    }
}

on_obj_option(Objs.TRAPDOOR_6435, "Climb-down") {
    player.lockingQueue(lockState = LockState.FULL) {
        wait(2)
        if (player.tile.z < 3247) {
            player.moveTo(Tile(3118, 9643))
        }
        else {
            player.moveTo(Tile(player.tile.x, player.tile.z + 6400))
        }
    }
}

// Night run 26-12: ladder 26518 also stands at six places outside the sewer (1931,4173 ...); the old handler here took 6400 off z there
// too and threw the climber off the map (z 30541). The sourced table (this spot) and the generic ladder rule answer all seven now.
