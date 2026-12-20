package gg.rsmod.plugins.content.areas.fremennik

/**
 * @author Alycia <https://github.com/alycii>
 */

// 34395 is reused outside the Slayer Dungeon. The Hermit's Cave has the same entrance and exit in the 667 map
// as in OSRS (Skretzo transports.tsv:2913-2915); its cave exit is 32738 in 667.
world.plugins.bindObjectOverride { player, obj, opt ->
    if (opt != 1) return@bindObjectOverride false
    val destination = when (obj.getTransform(player)) {
        Objs.CAVE_ENTRANCE_34395 -> when (obj.tile) {
            Tile(2796, 3614) -> Tile(2808, 10002)
            Tile(2857, 3578) -> Tile(2269, 4752)
            else -> return@bindObjectOverride false
        }
        Objs.CAVE_EXIT_32738 -> {
            if (obj.tile != Tile(2268, 4750)) return@bindObjectOverride false
            Tile(2858, 3577)
        }
        else -> return@bindObjectOverride false
    }
    player.moveTo(destination)
    true
}

on_obj_option(obj = Objs.TUNNEL_4500, option = "enter") {
    player.moveTo(2795, 3615)
}
