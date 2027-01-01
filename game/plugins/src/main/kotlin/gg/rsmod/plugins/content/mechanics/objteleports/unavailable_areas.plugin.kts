package gg.rsmod.plugins.content.mechanics.objteleports

/*
 * SWEEP-LOCS-LADDERS 06/08/09: the stairs and ladders of [UnavailableAreas] say 'This area is not available yet.'.
 */
UnavailableAreas.LOCS.forEach { (id, option) ->
    on_obj_option(obj = id, option = option) {
        player.message(UnavailableAreas.MESSAGE)
    }
}

// All Fired Up, a minigame that is not open: the beacons in the Wilderness and the chest with their logs (owner clicked them, live log 1-1-2027).
UnavailableAreas.MINIGAME_LOCS.forEach { (id, option) ->
    on_obj_option(obj = id, option = option) {
        player.message(UnavailableNpcs.MINIGAME)
    }
}

UnavailableAreas.OTHER_LOCS.forEach { (id, option) ->
    on_obj_option(obj = id, option = option) {
        player.message(UnavailableNpcs.OTHER)
    }
}
