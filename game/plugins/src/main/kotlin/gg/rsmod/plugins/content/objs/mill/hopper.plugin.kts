package gg.rsmod.plugins.content.objs.mill

/**
 * @author Alycia <https://github.com/alycii>
 */

val FULL_BIN_VARP = 695
val HOPPER_VARP = 694

/** The mill of Lumbridge and the windmill of Hosidius (OSRS map import; its hopper also says "Fill"). */
val HOSIDIUS_HOPPER = 68978

fun fill(player: Player) {
    if (!player.inventory.contains(Items.GRAIN)) {
        player.message("You don't have any grain to put in the hopper.")
        return
    }
    player.animate(Anims.LEAN_FORWARD_INTERACT)
    player.inventory.remove(Items.GRAIN)
    player.setVarp(HOPPER_VARP, player.getVarp(HOPPER_VARP) + 1)
    player.message("You put the grain in the hopper.")
}

listOf(Objs.HOPPER_36881, HOSIDIUS_HOPPER).filter { world.definitions.getNullable(ObjectDef::class.java, it) != null }.forEach { hopper ->
    on_item_on_obj(obj = hopper, item = Items.GRAIN) { fill(player) }
}
if (if_obj_has_option(HOSIDIUS_HOPPER, "Fill")) on_obj_option(obj = HOSIDIUS_HOPPER, option = "Fill") { fill(player) }
