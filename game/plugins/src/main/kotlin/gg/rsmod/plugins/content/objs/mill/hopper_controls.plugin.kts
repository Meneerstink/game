package gg.rsmod.plugins.content.objs.mill

/**
 * @author Alycia <https://github.com/alycii>
 */

val FULL_BIN_VARP = 695
val HOPPER_VARP = 694
val MAX_GRAIN = 30

fun operate(player: Player) {
    if (player.getVarp(HOPPER_VARP) == 0) {
        player.queue {
            player.animate(Anims.OPERATE_HOPPER)
            wait(world.getAnimationDelay(Anims.OPERATE_HOPPER))
            player.message("You operate the empty hopper. Nothing interesting happens.")
        }
        return
    }
    player.queue {
        player.animate(Anims.OPERATE_HOPPER)
        wait(world.getAnimationDelay(Anims.OPERATE_HOPPER))
        player.message("You operate the hopper. The grain slides down the chute.")
        // What is still in the bin stays in it (Darkan Windmills.kt: ground + deposited, thirty at most).
        val bin = player.getVarp(FULL_BIN_VARP)
        val ground = player.getVarp(HOPPER_VARP).coerceAtMost((MAX_GRAIN - bin).coerceAtLeast(0))
        player.setVarp(FULL_BIN_VARP, bin + ground)
        player.setVarp(HOPPER_VARP, player.getVarp(HOPPER_VARP) - ground)
    }
}

/** Lumbridge, the Cooks' Guild, Ardougne and Zanaris. */
listOf(Objs.HOPPER_CONTROLS, Objs.HOPPER_CONTROLS_24072, Objs.HOPPER_CONTROLS_2721, Objs.HOPPER_CONTROLS_52552).forEach { controls ->
    on_obj_option(obj = controls, option = "Operate") { operate(player) }
}
