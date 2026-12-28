package gg.rsmod.plugins.content.areas.lumbridge

import gg.rsmod.game.message.impl.LocAnimMessage

/** The flag on the roof of Lumbridge Castle: 2009scape LumbridgeNodePlugin (one player at a time; animations 9977, 9978, flag 9979). */
val FLAG = 37335
var flagFreeAt = 0

on_obj_option(obj = FLAG, option = "Raise") {
    if (world.currentCycle < flagFreeAt) return@on_obj_option
    flagFreeAt = world.currentCycle + 20
    val flag = player.getInteractingGameObj()
    player.lockingQueue {
        player.message("You start cranking the lever.")
        world.players.forEach { if (it.tile.isWithinRadius(flag.tile, 32)) it.write(LocAnimMessage(flag, 9979)) }
        player.animate(9977)
        wait(8)
        player.message("The flag reaches the top...")
        player.animate(9978)
        wait(1)
        player.forceChat("All Hail the Duke!")
        wait(3)
        player.message("...and slowly descends.")
    }
}
