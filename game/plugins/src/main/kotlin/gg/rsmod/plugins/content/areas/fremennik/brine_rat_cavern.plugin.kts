package gg.rsmod.plugins.content.areas.fremennik

import gg.rsmod.plugins.content.skills.agility.ObstacleApproachFailed
import gg.rsmod.plugins.content.skills.agility.exactMove
import gg.rsmod.plugins.content.skills.agility.face
import gg.rsmod.plugins.content.skills.agility.walkToTile

// Void's BrineRatCavern route, checked against the 667 cave objects in map square 10910.
val boulderHome = Tile(2691, 10124, 0)
val boulderRolled = Tile(2691, 10126, 0)
val pushTile = Tile(2692, 10123, 0)
val passage = Tile(2691, 10125, 0)
val exitApproaches = listOf(passage, Tile(2690, 10124, 0), Tile(2690, 10125, 0))
val shore = Tile(2729, 3734, 0)

on_npc_option(Npcs.BOULDER_3708, "Roll") {
    val boulder = player.getInteractingNpc()
    if (!boulder.spawnTile.sameAs(boulderHome)) return@on_npc_option

    player.lockingQueue(lockState = LockState.FULL) {
        try {
            walkToTile(player, pushTile)
        } catch (_: ObstacleApproachFailed) {
            player.message("You can't reach the boulder from here.")
            return@lockingQueue
        }

        if (boulder.tile.sameAs(boulderHome)) {
            face(player, Direction.NORTH)
            player.animate(Anims.HUMANOID_6131)
            player.playSound(Sfx.OLAF2_ROLL_BOULDER)
            player.message("You push the boulder aside.")
            boulder.teleportTo(boulderRolled)
            // Reset even if the player leaves or stops before using the exit.
            world.queue {
                wait(20)
                boulder.teleportTo(boulderHome)
            }
        }
        exactMove(player, passage, delay = 75, direction = Direction.NORTH, startDelay = 20)
    }
}

for (exit in listOf(Objs.CAVE_23157, Objs.CAVE_23158)) {
    // Both openings are set into the clipped wall. Allow the click from the passage side.
    world.plugins.setObjApproachDistance(exit, 2)
    on_obj_option(exit, "Exit") {
        val cave = player.getInteractingGameObj()
        if (cave.tile.x != 2689 || cave.tile.z !in 10124..10125 || cave.tile.height != 0) return@on_obj_option
        if (exitApproaches.any { player.tile.sameAs(it) }) {
            player.message("You squeeze through the gap and emerge on the shore.")
            player.moveTo(shore)
        } else {
            player.message("You can't reach the cave opening from here.")
        }
    }
}
