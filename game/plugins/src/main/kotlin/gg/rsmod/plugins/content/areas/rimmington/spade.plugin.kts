package gg.rsmod.plugins.content.areas.rimmington

import gg.rsmod.game.model.entity.DynamicObject

/**
 * SPELER-20261225-22 (owner: "2979, 3242, 0 take spade nothing interesting happns"). OSRS Wiki "Spade (scenery)": taking the spade at
 * the Rimmington mine gives a spade, "Only if the player does not currently have one in their inventory", and it is back after about
 * 30 seconds. The Wiki gives no chat lines: both messages are ADAPTED.
 */
val SPADE_RESPAWN = 50

on_obj_option(obj = Objs.SPADE_9662, option = "take") {
    val spade = player.getInteractingGameObj()
    when {
        !spade.isSpawned(world) -> return@on_obj_option
        player.inventory.contains(Items.SPADE) -> player.message("You already have a spade.")
        player.inventory.add(Items.SPADE, 1).hasFailed() -> player.message("You don't have enough inventory space.")
        else -> {
            player.animate(Anims.REACH_DOWN)
            player.playSound(Sfx.PICK2)
            world.remove(spade)
            world.queue {
                wait(SPADE_RESPAWN)
                world.spawn(DynamicObject(spade))
            }
        }
    }
}
