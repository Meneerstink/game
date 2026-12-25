package gg.rsmod.plugins.content.areas.gnomestronghold

import gg.rsmod.plugins.content.quests.foundation.bracket.TheGrandTree

/**
 * The gate of the Tree Gnome Stronghold.
 *
 * @author Alycia <https://github.com/alycii>
 *
 * QUESTS-VOLLEDIG 13: like OSRS the player walks through and the gate falls shut again (it used to stay open for good after the first click);
 * during The Grand Tree Glough's guards keep the player in, later out.
 */
val SOUTH = Tile(2461, 3382, 0)
val NORTH = Tile(2461, 3385, 0)
var gateOpen = false

on_obj_option(obj = Objs.GATE_190, option = "open") {
    val entering = player.tile.z < 3384
    player.queue {
        TheGrandTree.gateGuard(player, entering)?.let { guard ->
            guard()
            return@queue
        }
        val near = if (entering) SOUTH else NORTH
        val far = if (entering) NORTH else SOUTH
        player.walkTo(this, near)
        var waited = 0
        while (!player.tile.sameAs(near) && waited++ < 8) wait(1)
        if (!player.tile.sameAs(near)) return@queue
        if (!gateOpen) swing()
        wait(1)
        player.walkTo(this, far, detectCollision = false)
    }
}

/** Both leaves open for five ticks. */
fun swing() {
    gateOpen = true
    val closed = DynamicObject(id = Objs.GATE_190, type = 10, rot = 2, tile = Tile(x = 2459, z = 3383))
    val leaves =
        listOf(
            DynamicObject(id = 191, type = 10, rot = 2, tile = Tile(x = 2459, z = 3383)),
            DynamicObject(id = 192, type = 10, rot = 0, tile = Tile(x = 2462, z = 3383)),
        )
    world.remove(closed)
    leaves.forEach { world.spawn(it) }
    world.queue {
        wait(6)
        leaves.forEach { world.remove(it) }
        world.spawn(DynamicObject(closed))
        gateOpen = false
    }
}
