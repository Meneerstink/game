package gg.rsmod.plugins.content.mechanics.objteleports

/*
 * SWEEP-LOCS-LADDERS 06/08/09: the entrances and scenery of [UnavailableAreas] say so instead of 'Nothing interesting happens.'.
 * A fallback, so anything with its own code comes first, and a loc whose option sits in another form (39204) still answers.
 */
on_world_init {
    world.plugins.bindObjectFallback { player, obj, opt ->
        val id = obj.getTransform(player)
        val option = player.world.definitions.getNullable(ObjectDef::class.java, id)?.options?.getOrNull(opt - 1)
        val line = UnavailableAreas.lineFor(setOf(obj.id, id), option) ?: return@bindObjectFallback false
        player.message(line)
        true
    }
}
