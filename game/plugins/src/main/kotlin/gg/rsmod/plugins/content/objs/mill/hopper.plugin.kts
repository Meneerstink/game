package gg.rsmod.plugins.content.objs.mill

/**
 * @author Alycia <https://github.com/alycii>
 */

val FULL_BIN_VARP = 695
val HOPPER_VARP = 694
val MAX_GRAIN = 30

/**
 * Lumbridge, the Cooks' Guild, Ardougne, Zanaris (Darkan world-server-dev Windmills.kt: one store of grain and flour for all of them) and
 * the windmill of Hosidius (OSRS map import; its hopper also says "Fill").
 */
val HOSIDIUS_HOPPER = 68978

fun fill(player: Player) {
    if (!player.inventory.contains(Items.GRAIN)) {
        player.message("You don't have any grain to put in the hopper.")
        return
    }
    // Darkan Windmills.kt MAX_WHEAT: hopper and bin hold thirty together.
    if (player.getVarp(HOPPER_VARP) + player.getVarp(FULL_BIN_VARP) >= MAX_GRAIN) {
        player.message("The hopper and flour bin are full. There isn't enough room to deposit any more wheat.")
        return
    }
    player.animate(Anims.LEAN_FORWARD_INTERACT)
    player.inventory.remove(Items.GRAIN)
    player.setVarp(HOPPER_VARP, player.getVarp(HOPPER_VARP) + 1)
    player.message("You put the grain in the hopper.")
}

listOf(Objs.HOPPER_36881, 24071, 2717, 52551, HOSIDIUS_HOPPER).filter { world.definitions.getNullable(ObjectDef::class.java, it) != null }.forEach { hopper ->
    on_item_on_obj(obj = hopper, item = Items.GRAIN) { fill(player) }
}
if (if_obj_has_option(HOSIDIUS_HOPPER, "Fill")) on_obj_option(obj = HOSIDIUS_HOPPER, option = "Fill") { fill(player) }
