package gg.rsmod.plugins.content.mechanics.traversal

import gg.rsmod.plugins.content.skills.woodcutting.AxeType

/*
 * SPELER-20270102-42 (owner: "chop roots large root nothing tinterest happens"): the way between the Jadinko Lair and the jungle north of
 * Herblore Habitat. In the 667 cache the root in the lair (12321 @ 3024,9223) and the vine above it (12322 @ 2946,2885) share varbit 9513:
 * 0 = "Large root" with Chop-roots / a vine without options, 1 = both read "Enter". So the root is chopped once and both ways stay open.
 * Exit tile and animations (3414, then 11043) from the 718 donor Novite JadinkoLair.java.
 */
val JADINKO_ROOT_CUT = 9513
val JUNGLE_SIDE = Tile(2946, 2886, 0)
val LAIR_SIDE = Tile(3024, 9224, 0)

on_obj_option(obj = 12324, option = "chop-roots") {
    val root = player.getInteractingGameObj()
    val axe = AxeType.values.reversed().firstOrNull {
        player.skills.getMaxLevel(Skills.WOODCUTTING) >= it.level && (player.equipment.contains(it.item) || player.inventory.contains(it.item))
    }
    if (axe == null) {
        player.message("You need a hatchet to chop the roots.")
        return@on_obj_option
    }
    player.lockingQueue {
        player.faceTile(root.tile)
        player.animate(axe.animation)
        wait(4)
        player.animate(Anims.RESET)
        player.setVarbit(JADINKO_ROOT_CUT, 1)
        player.message("You chop away the roots and open a way through.")
    }
}

on_obj_option(obj = 12323, option = "enter") { squeeze(player, JUNGLE_SIDE) }
on_obj_option(obj = 12325, option = "enter") { squeeze(player, LAIR_SIDE) }

fun squeeze(player: Player, to: Tile) {
    val from = player.getInteractingGameObj().tile
    player.lockingQueue {
        player.faceTile(from)
        player.animate(3414)
        wait(5)
        player.moveTo(to)
        player.animate(11043)
    }
}
