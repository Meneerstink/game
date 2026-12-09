package gg.rsmod.plugins.content.mechanics.objteleports

/*
 * SWEEP-LOCS-LADDERS 06/08/09: the stairs and ladders of [UnavailableAreas] say 'This area is not available yet.'.
 */
UnavailableAreas.LOCS.forEach { (id, option) ->
    on_obj_option(obj = id, option = option) {
        player.message(UnavailableAreas.MESSAGE)
    }
}
