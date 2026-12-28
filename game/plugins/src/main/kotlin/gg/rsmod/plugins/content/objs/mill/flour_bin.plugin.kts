package gg.rsmod.plugins.content.objs.mill

import gg.rsmod.game.model.attr.EXRTA_FINE_FLOUR


val FULL_BIN_VARP = 695

fun takeFlour(player: Player) {
    if (!player.inventory.contains(Items.EMPTY_POT)) {
        player.queue {
            this.chatPlayer("I need an empty pot to hold the flour.")
        }
        return
    }

    player.queue {
        player.animate(Anims.POT_GATHER_FLOUR)
        wait(world.getAnimationDelay(Anims.POT_GATHER_FLOUR))

        // The pot can be gone and the bin empty again after the wait.
        if (player.getVarp(FULL_BIN_VARP) <= 0 || !player.inventory.remove(Items.EMPTY_POT).hasSucceeded()) return@queue
        if (player.attr[EXRTA_FINE_FLOUR] == true) {
            player.inventory.add(Items.EXTRA_FINE_FLOUR)
            player.attr.remove(EXRTA_FINE_FLOUR)
        } else {
            player.inventory.add(Items.POT_OF_FLOUR)
        }

        player.setVarp(FULL_BIN_VARP, player.getVarp(FULL_BIN_VARP) - 1)
        if (player.getVarp(FULL_BIN_VARP) == 0) {
            player.message("You fill a pot with the last of the flour in the bin.")
        } else {
            player.message("You fill a pot with flour from the bin.")
        }
    }
}

/** The full bins of Lumbridge, the Cooks' Guild, Ardougne and Zanaris: one store of flour, as in Darkan. */
listOf(36878, 24070, 1782, 52550).forEach { bin ->
    on_obj_option(obj = bin, option = "Take-flour") { takeFlour(player) }
}
